package com.cvdcms.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Base64;

/**
 * Codec ma hoa ID ban ghi database thanh token URL an toan (Opaque Resource Identifier),
 * ngan lo khoa chinh tuan tu va chan doan ID (ID Enumeration).
 */
@Component("idCodec")
public class UrlIdCodec {

    private static final String DOMAIN_VISIT = "CV_VISIT";
    private static final String DOMAIN_PATIENT = "CV_PATIE";
    private static final String DOMAIN_EMR = "CV_EMR__";
    private static final String DOMAIN_ACCOUNT = "CV_USER_";
    private static final String DOMAIN_STAFF = "CV_STAFF";
    private static final String DOMAIN_BRANCH = "CV_BRNCH";
    private static final String DOMAIN_NEWS = "CV_NEWS_";
    private static final String DOMAIN_LEAVE = "CV_LEAVE";
    private static final String DOMAIN_APPOINTMENT = "CV_APPT_";
    private static final String DOMAIN_TRANSFER = "CV_TRFRQ";
    private static final String DOMAIN_INVOICE = "CV_INVCE";
    private static final String DOMAIN_PAYMENT = "CV_PAYMT";
    private static final String DOMAIN_EXPENSE = "CV_EXPNS";
    private static final String DOMAIN_PAYROLL = "CV_PAYRL";
    private static final String DOMAIN_PAYROLL_ITEM = "CV_PLITM";
    private static final String DOMAIN_ADVANCE = "CV_ADVNC";
    private static final String DOMAIN_DISTRIBUTION = "CV_DISTR";
    private static final String DOMAIN_COMMISSION_POLICY = "CV_COMPL";
    private static final String DOMAIN_PRESCRIPTION = "CV_PRESC";
    private static final String DOMAIN_SUPPLIER = "CV_SUPPL";
    private static final String DOMAIN_STOCK_RECEIPT = "CV_SRCPT";

    private static final String PREFIX_VISIT = "vid_";
    private static final String PREFIX_PATIENT = "pid_";
    private static final String PREFIX_EMR = "emr_";
    private static final String PREFIX_ACCOUNT = "uid_";
    private static final String PREFIX_STAFF = "sid_";
    private static final String PREFIX_BRANCH = "bid_";
    private static final String PREFIX_NEWS = "nid_";
    private static final String PREFIX_LEAVE = "lid_";
    private static final String PREFIX_APPOINTMENT = "apt_";
    private static final String PREFIX_TRANSFER = "trf_";
    private static final String PREFIX_INVOICE = "inv_";
    private static final String PREFIX_PAYMENT = "pay_";
    private static final String PREFIX_EXPENSE = "exp_";
    private static final String PREFIX_PAYROLL = "prl_";
    private static final String PREFIX_PAYROLL_ITEM = "pli_";
    private static final String PREFIX_ADVANCE = "adv_";
    private static final String PREFIX_DISTRIBUTION = "dst_";
    private static final String PREFIX_COMMISSION_POLICY = "cmp_";
    private static final String PREFIX_PRESCRIPTION = "rx_";
    private static final String PREFIX_SUPPLIER = "sup_";
    private static final String PREFIX_STOCK_RECEIPT = "rcp_";

    private static final int TOKEN_BODY_LENGTH = 22;
    private static final Base64.Encoder URL_ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder URL_DECODER = Base64.getUrlDecoder();

    private static volatile UrlIdCodec sharedInstance = new UrlIdCodec();

    private final SecretKeySpec secretKeySpec;

    public UrlIdCodec() {
        this("cvdcms-opaque-url-codec-key-2026");
    }

    @org.springframework.beans.factory.annotation.Autowired
    public UrlIdCodec(@Value("${app.security.url-id-secret:cvdcms-opaque-url-codec-key-2026}") String secret) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] keyBytes = Arrays.copyOf(digest.digest(secret.getBytes(StandardCharsets.UTF_8)), 16);
            this.secretKeySpec = new SecretKeySpec(keyBytes, "AES");
            sharedInstance = this;
        } catch (Exception ex) {
            throw new IllegalStateException("Khong the khoi tao UrlIdCodec", ex);
        }
    }

    public static UrlIdCodec shared() {
        return sharedInstance;
    }

    public String encodeVisit(Long visitId) {
        return encode(PREFIX_VISIT, DOMAIN_VISIT, visitId);
    }

    public Long decodeVisitOrThrow(String ref) {
        return decodeOrThrow(PREFIX_VISIT, DOMAIN_VISIT, ref);
    }

    public Long decodeVisitOrNull(String ref) {
        return decodeOrNull(PREFIX_VISIT, DOMAIN_VISIT, ref);
    }

    public String encodePatient(Long patientId) {
        return encode(PREFIX_PATIENT, DOMAIN_PATIENT, patientId);
    }

    public Long decodePatientOrThrow(String ref) {
        return decodeOrThrow(PREFIX_PATIENT, DOMAIN_PATIENT, ref);
    }

    public Long decodePatientOrNull(String ref) {
        return decodeOrNull(PREFIX_PATIENT, DOMAIN_PATIENT, ref);
    }

    public String encodeEmr(Long emrId) {
        return encode(PREFIX_EMR, DOMAIN_EMR, emrId);
    }

    public Long decodeEmrOrThrow(String ref) {
        return decodeOrThrow(PREFIX_EMR, DOMAIN_EMR, ref);
    }

    public Long decodeEmrOrNull(String ref) {
        return decodeOrNull(PREFIX_EMR, DOMAIN_EMR, ref);
    }

    public String encodeAccount(Long userId) {
        return encode(PREFIX_ACCOUNT, DOMAIN_ACCOUNT, userId);
    }

    public Long decodeAccountOrThrow(String ref) {
        return decodeOrThrow(PREFIX_ACCOUNT, DOMAIN_ACCOUNT, ref);
    }

    public Long decodeAccountOrNull(String ref) {
        return decodeOrNull(PREFIX_ACCOUNT, DOMAIN_ACCOUNT, ref);
    }

    public String encodeStaff(Long staffId) {
        return encode(PREFIX_STAFF, DOMAIN_STAFF, staffId);
    }

    public Long decodeStaffOrThrow(String ref) {
        return decodeOrThrow(PREFIX_STAFF, DOMAIN_STAFF, ref);
    }

    public Long decodeStaffOrNull(String ref) {
        return decodeOrNull(PREFIX_STAFF, DOMAIN_STAFF, ref);
    }

    public String encodeBranch(Long branchId) {
        return encode(PREFIX_BRANCH, DOMAIN_BRANCH, branchId);
    }

    public Long decodeBranchOrThrow(String ref) {
        return decodeOrThrow(PREFIX_BRANCH, DOMAIN_BRANCH, ref);
    }

    public Long decodeBranchOrNull(String ref) {
        return decodeOrNull(PREFIX_BRANCH, DOMAIN_BRANCH, ref);
    }

    public String encodeNews(Long newsId) {
        return encode(PREFIX_NEWS, DOMAIN_NEWS, newsId);
    }

    public Long decodeNewsOrThrow(String ref) {
        return decodeOrThrow(PREFIX_NEWS, DOMAIN_NEWS, ref);
    }

    public Long decodeNewsOrNull(String ref) {
        return decodeOrNull(PREFIX_NEWS, DOMAIN_NEWS, ref);
    }

    public String encodeLeave(Long leaveId) {
        return encode(PREFIX_LEAVE, DOMAIN_LEAVE, leaveId);
    }

    public Long decodeLeaveOrThrow(String ref) {
        return decodeOrThrow(PREFIX_LEAVE, DOMAIN_LEAVE, ref);
    }

    public Long decodeLeaveOrNull(String ref) {
        return decodeOrNull(PREFIX_LEAVE, DOMAIN_LEAVE, ref);
    }

    public String encodeAppointment(Long appointmentId) {
        return encode(PREFIX_APPOINTMENT, DOMAIN_APPOINTMENT, appointmentId);
    }

    public Long decodeAppointmentOrThrow(String ref) {
        return decodeOrThrow(PREFIX_APPOINTMENT, DOMAIN_APPOINTMENT, ref);
    }

    public Long decodeAppointmentOrNull(String ref) {
        return decodeOrNull(PREFIX_APPOINTMENT, DOMAIN_APPOINTMENT, ref);
    }

    public String encodeTransfer(Long requestId) {
        return encode(PREFIX_TRANSFER, DOMAIN_TRANSFER, requestId);
    }

    public Long decodeTransferOrThrow(String ref) {
        return decodeOrThrow(PREFIX_TRANSFER, DOMAIN_TRANSFER, ref);
    }

    public Long decodeTransferOrNull(String ref) {
        return decodeOrNull(PREFIX_TRANSFER, DOMAIN_TRANSFER, ref);
    }

    public String encodeInvoice(Long invoiceId) {
        return encode(PREFIX_INVOICE, DOMAIN_INVOICE, invoiceId);
    }

    public Long decodeInvoiceOrThrow(String ref) {
        return decodeOrThrow(PREFIX_INVOICE, DOMAIN_INVOICE, ref);
    }

    public Long decodeInvoiceOrNull(String ref) {
        return decodeOrNull(PREFIX_INVOICE, DOMAIN_INVOICE, ref);
    }

    public String encodePayment(Long paymentId) {
        return encode(PREFIX_PAYMENT, DOMAIN_PAYMENT, paymentId);
    }

    public Long decodePaymentOrThrow(String ref) {
        return decodeOrThrow(PREFIX_PAYMENT, DOMAIN_PAYMENT, ref);
    }

    public Long decodePaymentOrNull(String ref) {
        return decodeOrNull(PREFIX_PAYMENT, DOMAIN_PAYMENT, ref);
    }

    public String encodeExpense(Long expenseId) {
        return encode(PREFIX_EXPENSE, DOMAIN_EXPENSE, expenseId);
    }

    public Long decodeExpenseOrThrow(String ref) {
        return decodeOrThrow(PREFIX_EXPENSE, DOMAIN_EXPENSE, ref);
    }

    public Long decodeExpenseOrNull(String ref) {
        return decodeOrNull(PREFIX_EXPENSE, DOMAIN_EXPENSE, ref);
    }

    public String encodePayroll(Long periodId) {
        return encode(PREFIX_PAYROLL, DOMAIN_PAYROLL, periodId);
    }

    public Long decodePayrollOrThrow(String ref) {
        return decodeOrThrow(PREFIX_PAYROLL, DOMAIN_PAYROLL, ref);
    }

    public Long decodePayrollOrNull(String ref) {
        return decodeOrNull(PREFIX_PAYROLL, DOMAIN_PAYROLL, ref);
    }

    public String encodePayrollItem(Long itemId) {
        return encode(PREFIX_PAYROLL_ITEM, DOMAIN_PAYROLL_ITEM, itemId);
    }

    public Long decodePayrollItemOrThrow(String ref) {
        return decodeOrThrow(PREFIX_PAYROLL_ITEM, DOMAIN_PAYROLL_ITEM, ref);
    }

    public Long decodePayrollItemOrNull(String ref) {
        return decodeOrNull(PREFIX_PAYROLL_ITEM, DOMAIN_PAYROLL_ITEM, ref);
    }

    public String encodeAdvance(Long advanceId) {
        return encode(PREFIX_ADVANCE, DOMAIN_ADVANCE, advanceId);
    }

    public Long decodeAdvanceOrThrow(String ref) {
        return decodeOrThrow(PREFIX_ADVANCE, DOMAIN_ADVANCE, ref);
    }

    public Long decodeAdvanceOrNull(String ref) {
        return decodeOrNull(PREFIX_ADVANCE, DOMAIN_ADVANCE, ref);
    }

    public String encodeDistribution(Long distributionId) {
        return encode(PREFIX_DISTRIBUTION, DOMAIN_DISTRIBUTION, distributionId);
    }

    public Long decodeDistributionOrThrow(String ref) {
        return decodeOrThrow(PREFIX_DISTRIBUTION, DOMAIN_DISTRIBUTION, ref);
    }

    public Long decodeDistributionOrNull(String ref) {
        return decodeOrNull(PREFIX_DISTRIBUTION, DOMAIN_DISTRIBUTION, ref);
    }

    public String encodeCommissionPolicy(Long policyId) {
        return encode(PREFIX_COMMISSION_POLICY, DOMAIN_COMMISSION_POLICY, policyId);
    }

    public Long decodeCommissionPolicyOrThrow(String ref) {
        return decodeOrThrow(PREFIX_COMMISSION_POLICY, DOMAIN_COMMISSION_POLICY, ref);
    }

    public Long decodeCommissionPolicyOrNull(String ref) {
        return decodeOrNull(PREFIX_COMMISSION_POLICY, DOMAIN_COMMISSION_POLICY, ref);
    }

    public String encodePrescription(Long prescriptionId) {
        return encode(PREFIX_PRESCRIPTION, DOMAIN_PRESCRIPTION, prescriptionId);
    }

    public Long decodePrescriptionOrThrow(String ref) {
        return decodeOrThrow(PREFIX_PRESCRIPTION, DOMAIN_PRESCRIPTION, ref);
    }

    public Long decodePrescriptionOrNull(String ref) {
        return decodeOrNull(PREFIX_PRESCRIPTION, DOMAIN_PRESCRIPTION, ref);
    }

    public String encodeSupplier(Long supplierId) {
        return encode(PREFIX_SUPPLIER, DOMAIN_SUPPLIER, supplierId);
    }

    public Long decodeSupplierOrThrow(String ref) {
        return decodeOrThrow(PREFIX_SUPPLIER, DOMAIN_SUPPLIER, ref);
    }

    public Long decodeSupplierOrNull(String ref) {
        return decodeOrNull(PREFIX_SUPPLIER, DOMAIN_SUPPLIER, ref);
    }

    public String encodeStockReceipt(Long receiptId) {
        return encode(PREFIX_STOCK_RECEIPT, DOMAIN_STOCK_RECEIPT, receiptId);
    }

    public Long decodeStockReceiptOrThrow(String ref) {
        return decodeOrThrow(PREFIX_STOCK_RECEIPT, DOMAIN_STOCK_RECEIPT, ref);
    }

    public Long decodeStockReceiptOrNull(String ref) {
        return decodeOrNull(PREFIX_STOCK_RECEIPT, DOMAIN_STOCK_RECEIPT, ref);
    }

    private String encode(String prefix, String domainTag8Bytes, Long id) {
        if (id == null || id <= 0) {
            return "";
        }
        try {
            byte[] tag = domainTag8Bytes.getBytes(StandardCharsets.US_ASCII);
            ByteBuffer plain = ByteBuffer.allocate(16);
            plain.put(tag, 0, 8);
            plain.putLong(id);

            Cipher cipher = Cipher.getInstance("AES/ECB/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, secretKeySpec);
            byte[] encrypted = cipher.doFinal(plain.array());
            return prefix + URL_ENCODER.encodeToString(encrypted);
        } catch (Exception ex) {
            throw new IllegalStateException("Khong the ma hoa dinh danh URL", ex);
        }
    }

    private Long decodeOrThrow(String prefix, String domainTag8Bytes, String ref) {
        Long id = decodeOrNull(prefix, domainTag8Bytes, ref);
        if (id == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Đường dẫn không hợp lệ hoặc đã hết hạn.");
        }
        return id;
    }

    private Long decodeOrNull(String prefix, String domainTag8Bytes, String ref) {
        if (ref == null || !ref.startsWith(prefix)) {
            return null;
        }
        String body = ref.substring(prefix.length());
        if (body.length() != TOKEN_BODY_LENGTH) {
            return null;
        }
        try {
            byte[] encrypted = URL_DECODER.decode(body);
            if (encrypted.length != 16) {
                return null;
            }
            Cipher cipher = Cipher.getInstance("AES/ECB/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, secretKeySpec);
            byte[] plain = cipher.doFinal(encrypted);
            byte[] expectedTag = domainTag8Bytes.getBytes(StandardCharsets.US_ASCII);
            for (int i = 0; i < 8; i++) {
                if (plain[i] != expectedTag[i]) {
                    return null;
                }
            }
            long decodedId = ByteBuffer.wrap(plain, 8, 8).getLong();
            return decodedId > 0 ? decodedId : null;
        } catch (Exception ex) {
            return null;
        }
    }
}

