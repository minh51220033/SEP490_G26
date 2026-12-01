package com.cvdcms.service;

import com.cvdcms.DTO.CustomerCareEscalateDTO;
import com.cvdcms.DTO.CustomerCareTaskDTO;
import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.*;
import com.cvdcms.repository.*;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.net.CookieManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.datasource.url=jdbc:h2:mem:cskh_upgrade_e2e_db;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000;NON_KEYWORDS=MONTH,YEAR",
                "spring.datasource.driver-class-name=org.h2.Driver",
                "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
                "spring.jpa.hibernate.ddl-auto=create-drop",
                "spring.jpa.show-sql=false",
                "spring.flyway.enabled=false",
                "spring.sql.init.mode=never"
        }
)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CustomerCareWorkflowUpgradeIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired private DiagnosisService diagnosisService;
    @Autowired private CustomerCareService customerCareService;
    @Autowired private CustomerCareAutomationService automationService;
    @Autowired private PasswordEncoder passwordEncoder;

    @Autowired private BranchRepository branchRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private PermissionRepository permissionRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private StaffProfileRepository staffRepository;
    @Autowired private PatientProfileRepository patientRepository;
    @Autowired private VisitRepository visitRepository;
    @Autowired private ClinicalExaminationRepository clinicalExaminationRepository;
    @Autowired private ExaminationDiagnosisRepository diagnosisRepository;
    @Autowired private AppointmentRepository appointmentRepository;
    @Autowired private CrmTaskRepository taskRepository;
    @Autowired private PrescriptionRepository prescriptionRepository;
    @Autowired private TreatmentPlanRepository treatmentPlanRepository;

    private Branch branch1;
    private Branch branch2;
    private User adminUser;
    private User receptionistBranch1;
    private User receptionistBranch2;
    private User doctorBranch1;
    private StaffProfile doctorStaff;
    private StaffProfile recStaff1;
    private PatientProfile patient;

    @BeforeAll
    void initFixture() {
        branch1 = createBranch("CN_U1", "Cơ sở Upgrade 1");
        branch2 = createBranch("CN_U2", "Cơ sở Upgrade 2");

        Permission pCare = ensurePermission("CUSTOMER_CARE_MANAGE", "Quản lý CSKH");
        Permission pAppt = ensurePermission("APPOINTMENT_MANAGE", "Quản lý lịch hẹn");
        Permission pClin = ensurePermission("CLINICAL_DAILY_VISITS", "Khám trong ngày");

        Role rAdmin = ensureRole("ADMIN", Set.of(pCare, pAppt, pClin));
        Role rRec = ensureRole("LE_TAN", Set.of(pCare, pAppt));
        Role rDoc = ensureRole("BAC_SI", Set.of(pCare, pClin));

        adminUser = createUser("admin_u1", "admin123", "0909000101", branch1, rAdmin);
        receptionistBranch1 = createUser("letan_u1", "admin123", "0909000102", branch1, rRec);
        receptionistBranch2 = createUser("letan_u2", "admin123", "0909000103", branch2, rRec);
        doctorBranch1 = createUser("bacsi_u1", "admin123", "0909000104", branch1, rDoc);

        doctorStaff = createStaff("BS_U1", "BS. Nguyễn Upgrade", "Bác sĩ RHM", doctorBranch1);
        recStaff1 = createStaff("LT_U1", "Lê Thị Lễ Tân 1", "Lễ tân", receptionistBranch1);
        createStaff("LT_U2", "Trần Thị Lễ Tân 2", "Lễ tân", receptionistBranch2);

        User patUser = createUser("pat_u1", "admin123", "0909000199", branch1, null);
        patient = new PatientProfile();
        patient.setUser(patUser);
        patient.setPatientCode("BN_UPG_01");
        patient.setFullName("Nguyễn Văn Upgrade");
        patient.setGender("Nam");
        patient.setAddress("Hà Nội");
        patient.setPhoneNumber("0919000199");
        patient.setPreferredBranch(branch1);
        patient = patientRepository.save(patient);
    }

    // ==================== TEST A: DOCTOR OPT-IN CSKH ====================

    @Test
    void testA_doctorCompleteExam_optOutCreatesZeroTasks_optInCreatesSingleNonDuplicateTask() {
        Visit visitOptOut = createExamReadyVisit("V_OPT_OUT");
        Visit completedOut = diagnosisService.completeClinicalExamination(visitOptOut.getVisitId(), "Khám xong không cần CSKH", false);
        assertEquals(VisitStatus.COMPLETED, completedOut.getStatus());

        // Scheduler & manual auto-generate MUST NOT create POST_TREATMENT_FOLLOWUP for opt-out visit
        automationService.catchUpMissedTasks();
        customerCareService.autoGenerateTasks(branch1.getBranchId(), adminUser.getUserId());
        assertFalse(existsByVisitAndCareType(visitOptOut.getVisitId(), CustomerCareTaskType.POST_TREATMENT_FOLLOWUP));

        // Opt-in creates exactly 1 POST_TREATMENT_FOLLOWUP task
        Visit visitOptIn = createExamReadyVisit("V_OPT_IN");
        Visit completedIn = diagnosisService.completeClinicalExamination(visitOptIn.getVisitId(), "Cần CSKH hỏi thăm", true);
        assertEquals(VisitStatus.COMPLETED, completedIn.getStatus());
        assertTrue(existsByVisitAndCareType(visitOptIn.getVisitId(), CustomerCareTaskType.POST_TREATMENT_FOLLOWUP));

        // Calling again must NOT duplicate
        assertFalse(automationService.createPostTreatmentTaskIfMissing(visitOptIn.getVisitId()));
        long count = taskRepository.findByTaskTypeIn(CrmTaskRepository.CUSTOMER_CARE_TYPES).stream()
                .filter(t -> visitOptIn.getVisitId().equals(t.getVisitId()) && t.getCareTaskType() == CustomerCareTaskType.POST_TREATMENT_FOLLOWUP)
                .count();
        assertEquals(1, count);

        // Prescription opt-out: scheduler & manual auto-generate MUST NOT create MEDICATION_REMINDER
        Prescription prOptOut = new Prescription();
        prOptOut.setPrescriptionCode("DT_OPT_OUT");
        prOptOut.setBranch(branch1);
        prOptOut.setPatientProfile(patient);
        prOptOut.setDoctor(doctorStaff);
        prOptOut.setVisit(visitOptOut);
        prOptOut.setDiagnosisText("Sâu men răng");
        prOptOut.setStatus(PrescriptionStatus.PENDING);
        prOptOut = prescriptionRepository.save(prOptOut);

        automationService.catchUpMissedTasks();
        customerCareService.autoGenerateTasks(branch1.getBranchId(), adminUser.getUserId());
        assertFalse(existsByPrescriptionAndCareType(prOptOut.getPrescriptionId(), CustomerCareTaskType.MEDICATION_REMINDER));

        // Prescription opt-in: creates exactly 1 MEDICATION_REMINDER and never duplicates
        Prescription prOptIn = new Prescription();
        prOptIn.setPrescriptionCode("DT_OPT_IN");
        prOptIn.setBranch(branch1);
        prOptIn.setPatientProfile(patient);
        prOptIn.setDoctor(doctorStaff);
        prOptIn.setVisit(visitOptIn);
        prOptIn.setDiagnosisText("Viêm nướu");
        prOptIn.setStatus(PrescriptionStatus.PENDING);
        prOptIn = prescriptionRepository.save(prOptIn);

        assertTrue(automationService.createMedicationReminderIfMissing(prOptIn.getPrescriptionId()));
        assertFalse(automationService.createMedicationReminderIfMissing(prOptIn.getPrescriptionId()));
        assertTrue(existsByPrescriptionAndCareType(prOptIn.getPrescriptionId(), CustomerCareTaskType.MEDICATION_REMINDER));
    }

    // ==================== TEST B: ESCALATION RESTRICTIONS ====================

    @Test
    void testB_escalationAllowedOnlyForClinicalTasks_blockedForReminderInstallmentAndNoShow() {
        CrmTask apptReminder = createTask("T_ESC_APPT", CustomerCareTaskType.APPOINTMENT_REMINDER, "Nhắc lịch", null);
        CrmTask paymentReminder = createTask("T_ESC_PAY", CustomerCareTaskType.PAYMENT_REMINDER, "Nhắc trả góp", null);
        CrmTask installmentTag = createTask("T_ESC_INST", CustomerCareTaskType.APPOINTMENT_REMINDER, "[TRA_GOP] Đợt 1", null);
        CrmTask noShowTask = createTask("T_ESC_NS", CustomerCareTaskType.NO_SHOW_RECALL, "Lịch lỡ hẹn", null);
        CrmTask postExamTask = createTask("T_ESC_POST", CustomerCareTaskType.POST_TREATMENT_FOLLOWUP, "Hỏi thăm sau khám", null);

        CustomerCareEscalateDTO req = new CustomerCareEscalateDTO();
        req.setEscalatedToDoctorId(doctorStaff.getStaffId());
        req.setEscalationReason("Bệnh nhân phản hồi đau nhức sau nhổ răng khôn");

        for (CrmTask disallowed : List.of(apptReminder, paymentReminder, installmentTag, noShowTask)) {
            CustomerCareTaskDTO detail = customerCareService.getTaskDetail(disallowed.getTaskId(), receptionistBranch1.getUserId());
            assertFalse(detail.isCanEscalateToDoctor(), "Task " + disallowed.getTaskCode() + " must not allow escalation");
            ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                    () -> customerCareService.escalateToDoctor(disallowed.getTaskId(), req, receptionistBranch1.getUserId()));
            assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        }

        // Clinical follow-up MUST still allow escalation
        CustomerCareTaskDTO clinicalDetail = customerCareService.getTaskDetail(postExamTask.getTaskId(), receptionistBranch1.getUserId());
        assertTrue(clinicalDetail.isCanEscalateToDoctor());
        CustomerCareTaskDTO escalated = customerCareService.escalateToDoctor(postExamTask.getTaskId(), req, receptionistBranch1.getUserId());
        assertEquals("ESCALATED_TO_DOCTOR", escalated.getStatus());
        assertEquals(doctorStaff.getStaffId(), escalated.getEscalatedToDoctorId());
    }

    // ==================== TEST C: APPOINTMENT & NO-SHOW INTEGRATION ====================

    @Test
    void testC_appointmentStateGuards_andNoShowRebookSynchronization() {
        // 1. CHECKED_IN appointment must NOT allow reschedule/cancel
        Appointment checkedIn = createAppointment("LH_CI_01", AppointmentStatus.CHECKED_IN, LocalDate.now().plusDays(1));
        CrmTask checkedInTask = createTask("T_CI_01", CustomerCareTaskType.APPOINTMENT_REMINDER, "Nhắc lịch đã check-in", checkedIn);
        CustomerCareTaskDTO ciDetail = customerCareService.getTaskDetail(checkedInTask.getTaskId(), receptionistBranch1.getUserId());
        assertFalse(ciDetail.isCanRescheduleAppointment());
        assertFalse(ciDetail.isCanCancelAppointment());
        assertNotNull(ciDetail.getAppointmentActionNote());
        assertTrue(ciDetail.getAppointmentActionNote().contains("CHECKED_IN"));

        MockHttpSession recSession = new MockHttpSession();
        recSession.setAttribute("loggedInUser", receptionistBranch1);
        ResponseStatusException conflict = assertThrows(ResponseStatusException.class,
                () -> customerCareService.cancelLinkedAppointment(checkedInTask.getTaskId(), "Khác", "Lý do test", recSession, receptionistBranch1.getUserId()));
        assertEquals(HttpStatus.CONFLICT, conflict.getStatusCode());

        // 2. NO_SHOW_RECALL allows rebooking when no newer appointment exists, then auto-closes when new appointment is created
        PatientProfile noShowPatient = createExtraPatient("pat_ns_c", "BN_NS_C", "0919000288");
        Appointment noShow = createAppointmentFor("LH_NS_01", AppointmentStatus.NO_SHOW, LocalDate.now().minusDays(1), noShowPatient);
        CrmTask noShowTask = createTaskFor("T_NS_01", CustomerCareTaskType.NO_SHOW_RECALL, "Gọi lại lịch lỡ hẹn", noShow, noShowPatient);
        CustomerCareTaskDTO nsDetail = customerCareService.getTaskDetail(noShowTask.getTaskId(), receptionistBranch1.getUserId());
        assertTrue(nsDetail.isCanRebookMissedAppointment());
        assertFalse(nsDetail.isCanCancelAppointment());

        Appointment replacement = createAppointmentFor("LH_NEW_01", AppointmentStatus.CONFIRMED, LocalDate.now().plusDays(3), noShowPatient);
        assertTrue(automationService.createAppointmentReminderIfMissing(replacement.getAppointmentId()));

        CrmTask syncedNoShow = taskRepository.findById(noShowTask.getTaskId()).orElseThrow();
        assertEquals(CustomerCareTaskStatus.COMPLETED, syncedNoShow.getCareStatus());
        assertTrue(syncedNoShow.getNotes().contains("LH_NEW_01"));
    }

    // ==================== TEST D: REAL HTTP SECURITY, CSRF, ROLE & BRANCH ISOLATION ====================

    @Test
    void testD_httpSecurity_reproducesOriginalCsrf403_andVerifiesRoleBranchAndSuccess() throws Exception {
        Appointment appt = createAppointment("LH_SEC_01", AppointmentStatus.CONFIRMED, LocalDate.now().plusDays(4));
        CrmTask task = createTask("T_SEC_01", CustomerCareTaskType.APPOINTMENT_REMINDER, "Nhắc lịch test bảo mật", appt);

        String cancelUrl = "http://localhost:" + port + "/api/customer-care/tasks/" + task.getTaskId() + "/cancel-appointment";
        String legacyUrl = "http://localhost:" + port + "/api/reception/appointments/" + appt.getAppointmentId() + "/cancel";
        String bodyJson = "{\"reasonCode\":\"Khác\",\"note\":\"Bệnh nhân bận đột xuất\"}";

        // 1. Unauthenticated request -> blocked (never 200)
        HttpClient anon = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();
        HttpResponse<String> anonResp = anon.send(HttpRequest.newBuilder(URI.create(cancelUrl))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(bodyJson)).build(), HttpResponse.BodyHandlers.ofString());
        assertTrue(anonResp.statusCode() == 401 || anonResp.statusCode() == 403 || anonResp.statusCode() == 302,
                "Expected auth rejection, got " + anonResp.statusCode());

        // 2. Reproduce original 403 Forbidden: authenticated ADMIN posting to CSRF-enforced /api/reception/appointments/{id}/cancel WITHOUT CSRF token
        HttpClient adminClient = loginClient("admin_u1", "admin123");
        HttpResponse<String> oldBugResp = adminClient.send(HttpRequest.newBuilder(URI.create(legacyUrl))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"cancelReason\":\"test\"}")).build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(403, oldBugResp.statusCode(), "Missing CSRF on /api/reception/appointments/** must be 403 Forbidden");

        // 3. Doctor (has CUSTOMER_CARE_MANAGE, lacks APPOINTMENT_MANAGE) -> 403 Forbidden
        HttpClient docClient = loginClient("bacsi_u1", "admin123");
        HttpResponse<String> docResp = docClient.send(HttpRequest.newBuilder(URI.create(cancelUrl))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(bodyJson)).build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(403, docResp.statusCode());

        // 4. Cross-branch receptionist (Branch 2 trying to cancel Branch 1 task) -> 403 Forbidden
        HttpClient rec2Client = loginClient("letan_u2", "admin123");
        HttpResponse<String> crossResp = rec2Client.send(HttpRequest.newBuilder(URI.create(cancelUrl))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(bodyJson)).build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(403, crossResp.statusCode());

        // 5. Authorized Branch 1 receptionist (CUSTOMER_CARE_MANAGE + APPOINTMENT_MANAGE) -> 200 OK + appointment CANCELLED + interaction logged
        HttpClient rec1Client = loginClient("letan_u1", "admin123");
        HttpResponse<String> okResp = rec1Client.send(HttpRequest.newBuilder(URI.create(cancelUrl))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(bodyJson)).build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, okResp.statusCode(), "Expected 200 OK, got " + okResp.statusCode() + ": " + okResp.body());

        Appointment cancelledAppt = appointmentRepository.findById(appt.getAppointmentId()).orElseThrow();
        assertEquals(AppointmentStatus.CANCELLED, cancelledAppt.getStatus());
        CrmTask closedTask = taskRepository.findById(task.getTaskId()).orElseThrow();
        assertTrue(closedTask.getCareStatus() == CustomerCareTaskStatus.COMPLETED || closedTask.getCareStatus() == CustomerCareTaskStatus.CANCELLED);
        assertFalse(closedTask.getInteractionsLog() == null || closedTask.getInteractionsLog().isEmpty());
    }

    // ==================== HELPERS ====================

    private HttpClient loginClient(String username, String rawPassword) throws Exception {
        CookieManager cookies = new CookieManager();
        HttpClient client = HttpClient.newBuilder()
                .cookieHandler(cookies)
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        // GET /login to obtain HTML CSRF input token (masked XorCsrfToken) and cookie
        HttpResponse<String> loginPage = client.send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/login")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        String csrfToken = "";
        java.util.regex.Matcher mInput = java.util.regex.Pattern
                .compile("name=\"_csrf\"[^>]*value=\"([^\"]+)\"")
                .matcher(loginPage.body());
        if (mInput.find()) {
            csrfToken = mInput.group(1);
        } else {
            java.util.regex.Matcher mMeta = java.util.regex.Pattern
                    .compile("name=\"_csrf\"[^>]*content=\"([^\"]+)\"")
                    .matcher(loginPage.body());
            if (mMeta.find()) {
                csrfToken = mMeta.group(1);
            }
        }
        String form = "username=" + URLEncoder.encode(username, StandardCharsets.UTF_8)
                + "&password=" + URLEncoder.encode(rawPassword, StandardCharsets.UTF_8)
                + "&_csrf=" + URLEncoder.encode(csrfToken, StandardCharsets.UTF_8);
        HttpRequest.Builder loginReq = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/login"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form));
        if (!csrfToken.isBlank()) {
            loginReq.header("X-CSRF-TOKEN", csrfToken);
        }
        HttpResponse<String> resp = client.send(loginReq.build(), HttpResponse.BodyHandlers.ofString());
        assertTrue(resp.statusCode() == 302 || resp.statusCode() == 200,
                "Login failed for " + username + ": HTTP " + resp.statusCode());
        return client;
    }

    private Branch createBranch(String code, String name) {
        Branch b = new Branch();
        b.setBranchCode(code);
        b.setBranchName(name);
        b.setAddress("Hà Nội");
        b.setPhone("0249999000");
        b.setOpeningTime(LocalTime.of(8, 0));
        b.setClosingTime(LocalTime.of(20, 0));
        b.setIsActive(true);
        return branchRepository.save(b);
    }

    private Permission ensurePermission(String code, String name) {
        return permissionRepository.findByPermissionCode(code).orElseGet(() -> {
            Permission p = new Permission();
            p.setPermissionCode(code);
            p.setDescription(name);
            p.setModule("CSKH");
            return permissionRepository.save(p);
        });
    }

    private Role ensureRole(String name, Set<Permission> perms) {
        return roleRepository.findByRoleName(name).orElseGet(() -> {
            Role r = new Role();
            r.setRoleName(name);
            r.setDescription(name);
            r.setIsActive(true);
            r.setPermissions(perms);
            return roleRepository.save(r);
        });
    }

    private User createUser(String username, String rawPassword, String phone, Branch branch, Role role) {
        User u = new User();
        u.setUsername(username);
        u.setPassword(passwordEncoder.encode(rawPassword));
        u.setEmail(username + "@cvdcms.local");
        u.setPhoneNumber(phone);
        u.setIsActive(true);
        u.setStatus("ACTIVE");
        u.setBranch(branch);
        u.setUserType(role == null ? UserType.PATIENT : UserType.STAFF);
        if (role != null) {
            u.setRoles(Set.of(role));
        }
        return userRepository.save(u);
    }

    private StaffProfile createStaff(String code, String name, String title, User user) {
        StaffProfile s = new StaffProfile();
        s.setStaffCode(code);
        s.setFullName(name);
        s.setPositionTitle(title);
        s.setStatus(StaffStatus.ACTIVE);
        s.setUser(user);
        return staffRepository.save(s);
    }

    private Visit createExamReadyVisit(String code) {
        Visit v = new Visit();
        v.setVisitCode(code);
        v.setBranch(branch1);
        v.setPatientProfile(patient);
        v.setPrimaryDoctor(doctorStaff);
        v.setStatus(VisitStatus.IN_EXAM);
        v.setCheckInAt(LocalDateTime.now());
        v = visitRepository.save(v);

        ClinicalExamination exam = new ClinicalExamination();
        exam.setVisit(v);
        exam.setPatientProfile(patient);
        exam.setDoctor(doctorStaff);
        exam.setChiefComplaint("Khám kiểm tra định kỳ");
        exam = clinicalExaminationRepository.save(exam);

        ExaminationDiagnosis diag = new ExaminationDiagnosis();
        diag.setVisit(v);
        diag.setClinicalExamination(exam);
        diag.setDiagnosisType(DiagnosisType.MAIN);
        diag.setDiagnosisText("Sâu men răng");
        diagnosisRepository.save(diag);

        TreatmentPlan plan = new TreatmentPlan();
        plan.setPlanCode("TP_" + code);
        plan.setPlanName("Kế hoạch điều trị " + code);
        plan.setBranch(branch1);
        plan.setDoctor(doctorStaff);
        plan.setPatientProfile(patient);
        plan.setStatus(TreatmentPlanStatus.IN_PROGRESS);
        plan.setTotalEstimatedCost(java.math.BigDecimal.ZERO);
        plan.setFinalEstimatedCost(java.math.BigDecimal.ZERO);
        plan.setTotalPaidAmount(java.math.BigDecimal.ZERO);
        treatmentPlanRepository.save(plan);
        return v;
    }

    private PatientProfile createExtraPatient(String username, String code, String phone) {
        User u = createUser(username, "admin123", phone, branch1, null);
        PatientProfile p = new PatientProfile();
        p.setUser(u);
        p.setPatientCode(code);
        p.setFullName("Bệnh nhân " + code);
        p.setGender("Nữ");
        p.setAddress("Hà Nội");
        p.setPhoneNumber(phone);
        p.setPreferredBranch(branch1);
        return patientRepository.save(p);
    }

    private Appointment createAppointment(String code, AppointmentStatus status, LocalDate date) {
        return createAppointmentFor(code, status, date, patient);
    }

    private Appointment createAppointmentFor(String code, AppointmentStatus status, LocalDate date, PatientProfile target) {
        Appointment a = new Appointment();
        a.setAppointmentCode(code);
        a.setBranch(branch1);
        a.setPatientProfile(target);
        a.setDoctor(doctorStaff);
        a.setAppointmentDate(date);
        a.setPreferredSession(PreferredSession.MORNING);
        a.setExpectedTime(LocalTime.of(9, 0));
        a.setDurationMinutes(30);
        a.syncExpectedEndTime();
        a.setStatus(status);
        a.setSource(AppointmentSource.RECEPTIONIST);
        a.setInitialSymptoms("Khám tổng quát");
        return appointmentRepository.save(a);
    }

    private boolean existsByVisitAndCareType(Long visitId, CustomerCareTaskType type) {
        return taskRepository.findByTaskTypeIn(CrmTaskRepository.CUSTOMER_CARE_TYPES).stream()
                .anyMatch(t -> visitId.equals(t.getVisitId()) && t.getCareTaskType() == type);
    }

    private boolean existsByPrescriptionAndCareType(Long prescriptionId, CustomerCareTaskType type) {
        return taskRepository.findByTaskTypeIn(CrmTaskRepository.CUSTOMER_CARE_TYPES).stream()
                .anyMatch(t -> prescriptionId.equals(t.getPrescriptionId()) && t.getCareTaskType() == type);
    }

    private CrmTask createTask(String code, CustomerCareTaskType type, String notes, Appointment appt) {
        return createTaskFor(code, type, notes, appt, patient);
    }

    private CrmTask createTaskFor(String code, CustomerCareTaskType type, String notes, Appointment appt, PatientProfile target) {
        CrmTask t = new CrmTask();
        t.setTaskCode(code);
        t.setBranch(branch1);
        t.setPatientProfile(target);
        t.setNotes(notes);
        t.setCareTaskType(type);
        t.setAppointment(appt);
        t.setAssignedStaff(recStaff1);
        t.setDueDate(LocalDate.now());
        t.setCareStatus(CustomerCareTaskStatus.PENDING);
        return taskRepository.save(t);
    }
}
