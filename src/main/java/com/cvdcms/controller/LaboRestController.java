package com.cvdcms.controller;

import com.cvdcms.DTO.LaboOrderRequestDTO;
import com.cvdcms.DTO.LaboOrderResponseDTO;
import com.cvdcms.entity.Supplier;
import com.cvdcms.entity.enums.LaboOrderStatus;
import com.cvdcms.repository.SupplierRepository;
import com.cvdcms.service.LaboOrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/doctor/labo-orders")
@RequiredArgsConstructor
@Slf4j
public class LaboRestController {

    private final LaboOrderService laboOrderService;
    private final SupplierRepository supplierRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.cvdcms.security.DoctorVisitAccess doctorVisitAccess;

    private jakarta.servlet.http.HttpSession currentHttpSession() {
        var attrs = org.springframework.web.context.request.RequestContextHolder.getRequestAttributes();
        return attrs instanceof org.springframework.web.context.request.ServletRequestAttributes sra
                ? sra.getRequest().getSession(false) : null;
    }

    private boolean isHttpRequestActive() {
        return org.springframework.web.context.request.RequestContextHolder.getRequestAttributes()
                instanceof org.springframework.web.context.request.ServletRequestAttributes;
    }

    private void authorizeLaboCreate(LaboOrderRequestDTO request) {
        if (doctorVisitAccess == null || !isHttpRequestActive()) {
            return;
        }
        jakarta.servlet.http.HttpSession session = currentHttpSession();
        if (request != null && request.getVisitId() != null) {
            doctorVisitAccess.requireActiveClinicalExam(session, request.getVisitId());
        } else if (request != null && request.getProfileId() != null) {
            doctorVisitAccess.requirePatientWrite(session, request.getProfileId());
        } else {
            doctorVisitAccess.requireAuthenticatedUser(session);
        }
        if (request != null && request.getBranchId() != null) {
            doctorVisitAccess.requireBranch(session, request.getBranchId());
        }
    }

    /** Lấy danh sách phiếu đặt làm răng Labo và thống kê theo lượt khám. */
    @GetMapping("/visit/{visitId}")
    public ResponseEntity<Map<String, Object>> getOrdersByVisit(@PathVariable Long visitId) {
        if (doctorVisitAccess != null && isHttpRequestActive()) {
            doctorVisitAccess.requireVisitRead(currentHttpSession(), visitId);
        }
        List<LaboOrderResponseDTO> list = laboOrderService.getOrdersByVisit(visitId);
        Map<String, Object> stats = laboOrderService.getLaboStatistics(visitId, null);

        Map<String, Object> res = new HashMap<>();
        res.put("success", true);
        res.put("data", list);
        res.put("stats", stats);
        return ResponseEntity.ok(res);
    }

    /** Lấy danh sách phiếu đặt làm răng Labo và thống kê theo hồ sơ bệnh nhân. */
    @GetMapping("/patient/{profileId}")
    public ResponseEntity<Map<String, Object>> getOrdersByPatient(@PathVariable Long profileId) {
        if (doctorVisitAccess != null && isHttpRequestActive()) {
            doctorVisitAccess.requirePatientRead(currentHttpSession(), profileId);
        }
        List<LaboOrderResponseDTO> list = laboOrderService.getOrdersByPatient(profileId);
        Map<String, Object> stats = laboOrderService.getLaboStatistics(null, profileId);

        Map<String, Object> res = new HashMap<>();
        res.put("success", true);
        res.put("data", list);
        res.put("stats", stats);
        return ResponseEntity.ok(res);
    }

    /** Tìm kiếm và lọc danh sách tất cả phiếu Labo theo từ khóa, trạng thái và nhà cung cấp. */
    @GetMapping
    public ResponseEntity<Map<String, Object>> getAllOrders(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "status", required = false) LaboOrderStatus status,
            @RequestParam(value = "supplierId", required = false) Long supplierId,
            @RequestParam(value = "visitId", required = false) Long visitId,
            @RequestParam(value = "profileId", required = false) Long profileId
    ) {
        com.cvdcms.entity.User currentUser = null;
        if (doctorVisitAccess != null && isHttpRequestActive()) {
            jakarta.servlet.http.HttpSession session = currentHttpSession();
            currentUser = doctorVisitAccess.requireAuthenticatedUser(session);
            if (visitId != null) {
                doctorVisitAccess.requireVisitRead(session, visitId);
            }
            if (profileId != null) {
                doctorVisitAccess.requirePatientRead(session, profileId);
            }
        }
        List<LaboOrderResponseDTO> list = laboOrderService.getAllOrders(keyword, status, supplierId, visitId, profileId);
        if (currentUser != null && doctorVisitAccess != null) {
            final com.cvdcms.entity.User filterUser = currentUser;
            list = list.stream()
                    .filter(o -> doctorVisitAccess.isBranchAllowed(filterUser, o.getBranchId()))
                    .toList();
        }
        Map<String, Object> stats;
        if (currentUser != null && doctorVisitAccess != null
                && visitId == null && profileId == null
                && doctorVisitAccess.resolveAccessibleBranchIds(currentUser) != null) {
            final com.cvdcms.entity.User filterUser = currentUser;
            stats = computeLaboStats(
                    laboOrderService.getAllOrders(null, null, null, null, null).stream()
                            .filter(o -> doctorVisitAccess.isBranchAllowed(filterUser, o.getBranchId()))
                            .toList());
        } else {
            stats = laboOrderService.getLaboStatistics(visitId, profileId);
        }

        Map<String, Object> res = new HashMap<>();
        res.put("success", true);
        res.put("data", list);
        res.put("stats", stats);
        return ResponseEntity.ok(res);
    }

    /** Tính thống kê phiếu Labo từ danh sách đã lọc theo phạm vi chi nhánh. */
    public static Map<String, Object> computeLaboStats(List<LaboOrderResponseDTO> orders) {
        List<LaboOrderResponseDTO> safeList = orders != null ? orders : List.of();
        long total = safeList.size();
        long sent = safeList.stream().filter(o -> o.getStatus() == LaboOrderStatus.SENT).count();
        long processing = safeList.stream().filter(o -> o.getStatus() == LaboOrderStatus.PROCESSING).count();
        long delivered = safeList.stream().filter(o -> o.getStatus() == LaboOrderStatus.DELIVERED).count();
        long fitted = safeList.stream().filter(o -> o.getStatus() == LaboOrderStatus.FITTED_SUCCESS).count();
        long withImage = safeList.stream().filter(o -> o.getImageUrl() != null && !o.getImageUrl().isBlank()).count();
        Map<String, Object> stats = new HashMap<>();
        stats.put("total", total);
        stats.put("sent", sent);
        stats.put("processing", processing);
        stats.put("delivered", delivered);
        stats.put("fitted", fitted);
        stats.put("withImage", withImage);
        return stats;
    }

    /** Xem chi tiết một phiếu đặt làm răng Labo theo mã phiếu. */
    @GetMapping("/{laboId}")
    public ResponseEntity<Map<String, Object>> getOrderById(@PathVariable Long laboId) {
        if (doctorVisitAccess != null && isHttpRequestActive()) {
            doctorVisitAccess.requireLaboOrder(currentHttpSession(), laboId, false);
        }
        LaboOrderResponseDTO order = laboOrderService.getOrderById(laboId);
        if (order == null) {
            Map<String, Object> err = new HashMap<>();
            err.put("success", false);
            err.put("message", "Không tìm thấy phiếu đặt xưởng.");
            return ResponseEntity.status(404).body(err);
        }
        Map<String, Object> res = new HashMap<>();
        res.put("success", true);
        res.put("data", order);
        return ResponseEntity.ok(res);
    }

    /** Tạo mới phiếu đặt làm răng Labo bằng dữ liệu JSON. */
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> createOrderJson(@RequestBody LaboOrderRequestDTO request) {
        authorizeLaboCreate(request);
        Map<String, Object> res = new HashMap<>();
        try {
            LaboOrderResponseDTO created = laboOrderService.createOrder(request, null);
            res.put("success", true);
            res.put("message", "Tạo phiếu đặt xưởng / gửi mẫu thành công!");
            res.put("data", created);
            return ResponseEntity.ok(res);
        } catch (Exception e) {
            log.error("Error creating labo order: ", e);
            res.put("success", false);
            res.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(res);
        }
    }

    /** Tạo mới phiếu đặt làm răng Labo kèm tệp ảnh mẫu đính kèm (multipart). */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> createOrderMultipart(
            @ModelAttribute LaboOrderRequestDTO request,
            @RequestParam(value = "imageFile", required = false) MultipartFile imageFile
    ) {
        authorizeLaboCreate(request);
        Map<String, Object> res = new HashMap<>();
        try {
            LaboOrderResponseDTO created = laboOrderService.createOrder(request, imageFile);
            res.put("success", true);
            res.put("message", "Tạo phiếu đặt xưởng & đính kèm ảnh thành công!");
            res.put("data", created);
            return ResponseEntity.ok(res);
        } catch (Exception e) {
            log.error("Error creating labo order multipart: ", e);
            res.put("success", false);
            res.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(res);
        }
    }

    /** Cập nhật thông tin phiếu đặt làm răng Labo. */
    @PutMapping(value = "/{laboId}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> updateOrderJson(
            @PathVariable Long laboId,
            @RequestBody LaboOrderRequestDTO request
    ) {
        if (doctorVisitAccess != null && isHttpRequestActive()) {
            doctorVisitAccess.requireLaboOrder(currentHttpSession(), laboId, true);
        }
        Map<String, Object> res = new HashMap<>();
        try {
            LaboOrderResponseDTO updated = laboOrderService.updateOrder(laboId, request, null);
            res.put("success", true);
            res.put("message", "Cập nhật phiếu đặt xưởng thành công!");
            res.put("data", updated);
            return ResponseEntity.ok(res);
        } catch (Exception e) {
            log.error("Error updating labo order: ", e);
            res.put("success", false);
            res.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(res);
        }
    }

    /** Chuyển trạng thái xử lý của phiếu Labo (đã gửi xưởng, đã nhận, bảo hành...). */
    @PatchMapping("/{laboId}/status")
    public ResponseEntity<Map<String, Object>> updateStatus(
            @PathVariable Long laboId,
            @RequestBody Map<String, String> body
    ) {
        if (doctorVisitAccess != null && isHttpRequestActive()) {
            doctorVisitAccess.requireLaboOrder(currentHttpSession(), laboId, true);
        }
        Map<String, Object> res = new HashMap<>();
        try {
            String statusStr = body.get("status");
            String note = body.get("note");
            LaboOrderStatus status = LaboOrderStatus.valueOf(statusStr.toUpperCase());
            LaboOrderResponseDTO updated = laboOrderService.updateStatus(laboId, status, note);
            res.put("success", true);
            res.put("message", "Cập nhật trạng thái phiếu thành công!");
            res.put("data", updated);
            return ResponseEntity.ok(res);
        } catch (Exception e) {
            log.error("Error updating labo status: ", e);
            res.put("success", false);
            res.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(res);
        }
    }

    /** Tải lên hoặc gắn đường dẫn ảnh cho phiếu Labo. */
    @PostMapping("/{laboId}/upload-image")
    public ResponseEntity<Map<String, Object>> uploadImage(
            @PathVariable Long laboId,
            @RequestParam(value = "file", required = false) MultipartFile file,
            @RequestParam(value = "directUrl", required = false) String directUrl
    ) {
        if (doctorVisitAccess != null && isHttpRequestActive()) {
            doctorVisitAccess.requireLaboOrder(currentHttpSession(), laboId, true);
        }
        Map<String, Object> res = new HashMap<>();
        try {
            LaboOrderResponseDTO updated = laboOrderService.uploadImage(laboId, file, directUrl);
            res.put("success", true);
            res.put("message", "Đính kèm ảnh giấy xét nghiệm / phiếu labo thành công!");
            res.put("data", updated);
            return ResponseEntity.ok(res);
        } catch (Exception e) {
            log.error("Error uploading labo image: ", e);
            res.put("success", false);
            res.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(res);
        }
    }

    /** Xóa một phiếu đặt làm răng Labo. */
    @DeleteMapping("/{laboId}")
    public ResponseEntity<Map<String, Object>> deleteOrder(@PathVariable Long laboId) {
        if (doctorVisitAccess != null && isHttpRequestActive()) {
            doctorVisitAccess.requireLaboOrder(currentHttpSession(), laboId, true);
        }
        Map<String, Object> res = new HashMap<>();
        try {
            laboOrderService.deleteOrder(laboId);
            res.put("success", true);
            res.put("message", "Đã xóa phiếu đặt xưởng thành công!");
            return ResponseEntity.ok(res);
        } catch (Exception e) {
            log.error("Error deleting labo order: ", e);
            res.put("success", false);
            res.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(res);
        }
    }

    /** Lấy danh sách nhà cung cấp / xưởng Labo phục vụ chọn khi tạo phiếu. */
    @GetMapping("/suppliers")
    public ResponseEntity<Map<String, Object>> getSuppliers() {
        if (doctorVisitAccess != null && isHttpRequestActive()) {
            doctorVisitAccess.requireAuthenticatedUser(currentHttpSession());
        }
        List<Supplier> suppliers = supplierRepository.findAll();
        Map<String, Object> res = new HashMap<>();
        res.put("success", true);
        res.put("data", suppliers);
        return ResponseEntity.ok(res);
    }
}
