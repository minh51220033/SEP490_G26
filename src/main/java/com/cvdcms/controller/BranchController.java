package com.cvdcms.controller;

import com.cvdcms.DTO.BranchConfigDTO;
import com.cvdcms.DTO.DentalChairDTO;
import com.cvdcms.DTO.RoomDTO;
import com.cvdcms.entity.Branch;
import com.cvdcms.entity.ClinicResource;
import com.cvdcms.entity.enums.ChairStatus;
import com.cvdcms.entity.enums.RoomStatus;
import com.cvdcms.entity.enums.RoomType;
import com.cvdcms.security.UrlIdCodec;
import com.cvdcms.service.BranchService;
import com.cvdcms.service.DentalChairService;
import com.cvdcms.service.RoomService;
import jakarta.servlet.http.HttpSession;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.cvdcms.entity.User;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.LinkedHashSet;
import java.util.UUID;

// FT40 - Quản lý Chi nhánh, Phòng khám & Ghế nha (SCR-40.1, 40.2, 40.3).
@Controller
@RequestMapping("/admin/branches")
public class BranchController {

    private final BranchService branchService;
    private final RoomService roomService;
    private final DentalChairService chairService;
    private final com.cvdcms.service.BranchBankAccountService branchBankAccountService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private UrlIdCodec urlIdCodec;

    private UrlIdCodec idCodec() {
        return urlIdCodec != null ? urlIdCodec : UrlIdCodec.shared();
    }

    public BranchController(
            BranchService branchService,
            RoomService roomService,
            DentalChairService chairService,
            com.cvdcms.service.BranchBankAccountService branchBankAccountService) {
        this.branchService = branchService;
        this.roomService = roomService;
        this.chairService = chairService;
        this.branchBankAccountService = branchBankAccountService;
    }

    // Đưa thông tin người dùng từ session vào model để layout chung (sidebar, topbar) hiển thị đúng.
    private void addLayoutAttributes(HttpSession session, Model model) {
        model.addAttribute("roleNames", session.getAttribute("roleNames"));

        Object user = session.getAttribute("loggedInUser");
        if (user instanceof User u) {
            model.addAttribute("displayName", u.getUsername());
        }
    }

    // GET /admin/branches - SCR-40.1: danh sách chi nhánh kèm số phòng / số ghế.
    @GetMapping
    public String listBranches(Model model, HttpSession session) {
        addLayoutAttributes(session, model);

        List<Branch> branches;
        Object loggedObj = session.getAttribute("loggedInUser");
        if (loggedObj instanceof User u && u.getUserId() != null
                && !Boolean.TRUE.equals(model.getAttribute("isSystemAdmin"))) {
            branches = branchService.getUserAccessibleBranches(u.getUserId());
        } else {
            branches = branchService.getAllBranches();
        }
        Map<Long, Integer> roomCounts = new HashMap<>();
        Map<Long, Integer> chairCounts = new HashMap<>();
        Map<Long, Boolean> canDeleteMap = new HashMap<>();
        for (Branch b : branches) {
            roomCounts.put(b.getBranchId(), roomService.getRoomsByBranch(b.getBranchId()).size());
            chairCounts.put(b.getBranchId(), chairService.getChairsByBranch(b.getBranchId()).size());
            canDeleteMap.put(b.getBranchId(), branchService.canDeleteBranch(b.getBranchId()));
        }

        model.addAttribute("branches", branches);
        model.addAttribute("roomCounts", roomCounts);
        model.addAttribute("chairCounts", chairCounts);
        model.addAttribute("canDeleteMap", canDeleteMap);
        model.addAttribute("managers", branchService.getPotentialManagers());
        model.addAttribute("managerDisplayMap", branchService.getManagerDisplayMap());

        // Thống kê KPI tổng quan (Đồng bộ chuẩn /doctor/daily-visits)
        int totalRooms = roomCounts.values().stream().mapToInt(Integer::intValue).sum();
        int totalChairs = chairCounts.values().stream().mapToInt(Integer::intValue).sum();
        long activeBranches = branches.stream().filter(b -> Boolean.TRUE.equals(b.getIsActive())).count();

        model.addAttribute("totalBranchesCount", branches.size());
        model.addAttribute("activeBranchesCount", activeBranches);
        model.addAttribute("totalRoomsCount", totalRooms);
        model.addAttribute("totalChairsCount", totalChairs);

        // Trích xuất danh sách địa phương / khu vực thực tế từ dữ liệu chi nhánh (hoàn toàn động, không fix cứng)
        Set<String> locations = new LinkedHashSet<>();
        for (Branch b : branches) {
            String addr = b.getAddress();
            if (addr != null && !addr.isBlank()) {
                String loc = addr.trim();
                int lastComma = loc.lastIndexOf(',');
                if (lastComma >= 0 && lastComma < loc.length() - 1) {
                    loc = loc.substring(lastComma + 1).trim();
                }
                if (!loc.isBlank()) {
                    locations.add(loc);
                }
            }
        }
        model.addAttribute("locations", locations);

        // Tạo đối tượng rỗng để Thymeleaf liên kết dữ liệu biểu mẫu.
        model.addAttribute("branchForm", new Branch());

        return "branch/list";
    }

    // POST /admin/branches - Thêm chi nhánh mới (chỉ Admin toàn hệ thống).
    @PostMapping
    public String createBranch(
            @ModelAttribute("branchForm") Branch branch,
            @RequestParam(value = "imageFile", required = false) MultipartFile imageFile,
            HttpSession session,
            Model model,
            RedirectAttributes redirectAttributes) {

        if (!Boolean.TRUE.equals(model.getAttribute("isSystemAdmin"))) {
            redirectAttributes.addFlashAttribute("errorMessage", "Chỉ Quản trị viên toàn hệ thống mới được phép tạo thêm cơ sở mới.");
            return "redirect:/admin/branches";
        }

        try {
            if (imageFile != null && !imageFile.isEmpty()) {
                branch.setImageUrl(saveBranchImage(imageFile));
            }
            branchService.createBranch(branch);
            redirectAttributes.addFlashAttribute("successMessage", "Thêm chi nhánh thành công.");
            if (branch.getBranchId() != null) {
                redirectAttributes.addFlashAttribute("highlightId", branch.getBranchId());
            } else if (branch.getBranchCode() != null) {
                redirectAttributes.addFlashAttribute("highlightId", branch.getBranchCode());
            }
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }

        return "redirect:/admin/branches";
    }

    // GET /admin/branches/{id} - SCR-40.2 & 40.3: chi tiết chi nhánh, sơ đồ phòng - ghế, cấu hình.
    @GetMapping("/{id}")
    public String branchDetail(
            @PathVariable("id") String idRef,
            Model model,
            HttpSession session,
            RedirectAttributes redirectAttributes) {
        Long id = idCodec().decodeBranchOrThrow(idRef);

        Object loggedObj = session.getAttribute("loggedInUser");
        if (loggedObj instanceof User u && u.getUserId() != null
                && !branchService.canUserAccessBranch(u.getUserId(), id)) {
            redirectAttributes.addFlashAttribute("errorMessage", "Bạn chỉ có quyền quản lý cơ sở trực thuộc của mình.");
            return "redirect:/admin/branches";
        }

        Branch branch;
        try {
            branch = branchService.getBranchById(id);
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/admin/branches";
        }

        addLayoutAttributes(session, model);

        List<ClinicResource> rooms = roomService.getRoomsByBranch(id);
        List<ClinicResource> chairs = chairService.getChairsByBranch(id);

        // Gom ghế theo phòng; ghế chưa gán phòng để riêng.
        Map<Long, List<ClinicResource>> chairsByRoom = new LinkedHashMap<>();
        for (ClinicResource room : rooms) {
            chairsByRoom.put(room.getRoomId(), new ArrayList<>());
        }
        List<ClinicResource> unassignedChairs = new ArrayList<>();
        for (ClinicResource chair : chairs) {
            if (chair.getRoom() != null && chairsByRoom.containsKey(chair.getRoom().getRoomId())) {
                chairsByRoom.get(chair.getRoom().getRoomId()).add(chair);
            } else {
                unassignedChairs.add(chair);
            }
        }

        BranchConfigDTO config = new BranchConfigDTO();
        config.setAllowedIpRange(branch.getAllowedIpRange());
        config.setTvConfigJson(branch.getTvConfigJson());
        config.setOpeningTime(branch.getOpeningTime());
        config.setClosingTime(branch.getClosingTime());
        config.setWorkingDays(branch.getWorkingDays());

        model.addAttribute("branch", branch);
        model.addAttribute("rooms", rooms);
        model.addAttribute("chairsByRoom", chairsByRoom);
        model.addAttribute("unassignedChairs", unassignedChairs);
        model.addAttribute("totalChairs", chairs.size());
        model.addAttribute("availableChairs", chairService.countByStatus(id, ChairStatus.AVAILABLE));
        model.addAttribute("inUseChairs", chairService.countByStatus(id, ChairStatus.IN_USE));
        model.addAttribute("maintenanceChairs", chairService.countByStatus(id, ChairStatus.MAINTENANCE));
        model.addAttribute("config", config);
        model.addAttribute("roomTypes", RoomType.values());
        model.addAttribute("roomStatuses", RoomStatus.values());
        model.addAttribute("chairStatuses", ChairStatus.values());
        model.addAttribute("managers", branchService.getPotentialManagers());
        model.addAttribute("managerDisplayMap", branchService.getManagerDisplayMap());
        model.addAttribute("bankAccounts", branchBankAccountService.getAccountsByBranch(id));
        model.addAttribute("popularBanks", AdminBankAccountController.POPULAR_BANKS);

        return "branch/detail";
    }

    private boolean hasBranchAccess(HttpSession session, Long branchId) {
        if (session == null || !(session.getAttribute("loggedInUser") instanceof User u) || u.getUserId() == null) {
            return false;
        }
        return branchService.canUserAccessBranch(u.getUserId(), branchId);
    }

    // POST /admin/branches/{id}/update - Cập nhật thông tin cơ bản.
    @PostMapping("/{id}/update")
    public String updateBranch(
            @PathVariable("id") String idRef,
            @ModelAttribute Branch branch,
            @RequestParam(value = "imageFile", required = false) MultipartFile imageFile,
            HttpSession session,
            RedirectAttributes redirectAttributes) {
        Long id = idCodec().decodeBranchOrThrow(idRef);
        if (!hasBranchAccess(session, id)) {
            redirectAttributes.addFlashAttribute("errorMessage", "Bạn chỉ có quyền cập nhật cơ sở trong phạm vi quản lý của mình.");
            return "redirect:/admin/branches";
        }

        return handle(id, redirectAttributes, "Đã cập nhật thông tin chi nhánh.",
                () -> {
                    if (imageFile != null && !imageFile.isEmpty()) {
                        branch.setImageUrl(saveBranchImage(imageFile));
                    }
                    branchService.updateBranch(id, branch);
                }, "pane-settings");
    }

    private String saveBranchImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return null;
        }
        long maxSizeBytes = 5L * 1024 * 1024;
        if (file.getSize() > maxSizeBytes) {
            throw new IllegalArgumentException("Ảnh cơ sở không được vượt quá 5MB.");
        }
        String originalFilename = file.getOriginalFilename();
        String ext = "";
        if (originalFilename != null && originalFilename.lastIndexOf('.') >= 0) {
            ext = originalFilename.substring(originalFilename.lastIndexOf('.')).toLowerCase(Locale.ROOT);
        }
        if (!Set.of(".jpg", ".jpeg", ".png", ".webp").contains(ext)) {
            throw new IllegalArgumentException("Chỉ hỗ trợ định dạng ảnh JPG, JPEG, PNG hoặc WEBP.");
        }
        try {
            Path dir = Paths.get("uploads", "images").toAbsolutePath().normalize();
            Files.createDirectories(dir);
            String fileName = "branch_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12) + ext;
            Path target = dir.resolve(fileName);
            Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
            return "/uploads/images/" + fileName;
        } catch (IOException ex) {
            throw new IllegalArgumentException("Không thể lưu ảnh cơ sở: " + ex.getMessage());
        }
    }

    // POST /admin/branches/{id}/config - Cấu hình IP Wifi, TV, giờ làm việc.
    @PostMapping("/{id}/config")
    public String updateConfig(
            @PathVariable("id") String idRef,
            @ModelAttribute BranchConfigDTO config,
            HttpSession session,
            RedirectAttributes redirectAttributes) {
        Long id = idCodec().decodeBranchOrThrow(idRef);
        if (!hasBranchAccess(session, id)) {
            redirectAttributes.addFlashAttribute("errorMessage", "Bạn chỉ có quyền cấu hình cơ sở trong phạm vi quản lý của mình.");
            return "redirect:/admin/branches";
        }

        return handle(id, redirectAttributes, "Đã lưu cấu hình chi nhánh.",
                () -> branchService.updateBranchConfig(id, config), "pane-settings");
    }

    // POST /admin/branches/{id}/deactivate - Ngừng hoạt động, không xóa bản ghi (chỉ Admin toàn hệ thống).
    @PostMapping("/{id}/deactivate")
    public String deactivateBranch(@PathVariable("id") String idRef, Model model, RedirectAttributes redirectAttributes) {
        Long id = idCodec().decodeBranchOrThrow(idRef);
        if (!Boolean.TRUE.equals(model.getAttribute("isSystemAdmin"))) {
            redirectAttributes.addFlashAttribute("errorMessage", "Chỉ Quản trị viên toàn hệ thống mới được ngừng hoạt động cơ sở.");
            return "redirect:/admin/branches";
        }
        try {
            branchService.deactivateBranch(id);
            redirectAttributes.addFlashAttribute("successMessage", "Đã ngừng hoạt động chi nhánh.");
            redirectAttributes.addFlashAttribute("highlightId", id);
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/branches";
    }

    // POST /admin/branches/{id}/activate - Kích hoạt lại chi nhánh (chỉ Admin toàn hệ thống).
    @PostMapping("/{id}/activate")
    public String activateBranch(@PathVariable("id") String idRef, Model model, RedirectAttributes redirectAttributes) {
        Long id = idCodec().decodeBranchOrThrow(idRef);
        if (!Boolean.TRUE.equals(model.getAttribute("isSystemAdmin"))) {
            redirectAttributes.addFlashAttribute("errorMessage", "Chỉ Quản trị viên toàn hệ thống mới được kích hoạt lại cơ sở.");
            return "redirect:/admin/branches";
        }
        try {
            branchService.activateBranch(id);
            redirectAttributes.addFlashAttribute("successMessage", "Đã kích hoạt chi nhánh.");
            redirectAttributes.addFlashAttribute("highlightId", id);
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/branches";
    }

    // POST /admin/branches/{id}/delete - Xóa chi nhánh tạo nhầm (chỉ Admin toàn hệ thống).
    @PostMapping("/{id}/delete")
    public String deleteBranch(@PathVariable("id") String idRef, Model model, RedirectAttributes redirectAttributes) {
        Long id = idCodec().decodeBranchOrThrow(idRef);
        if (!Boolean.TRUE.equals(model.getAttribute("isSystemAdmin"))) {
            redirectAttributes.addFlashAttribute("errorMessage", "Chỉ Quản trị viên toàn hệ thống mới được xóa cơ sở.");
            return "redirect:/admin/branches";
        }
        try {
            branchService.deleteBranch(id);
            redirectAttributes.addFlashAttribute("successMessage", "Đã xóa chi nhánh thành công.");
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        } catch (DataIntegrityViolationException ex) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    "Không thể xóa chi nhánh vì đang có dữ liệu liên kết (phòng khám, nhân sự, lịch hẹn hoặc hóa đơn). Vui lòng dùng 'Ngừng hoạt động'.");
        }
        return "redirect:/admin/branches";
    }

    // ===================== PHÒNG KHÁM =====================

    @PostMapping("/{id}/rooms")
    public String createRoom(
            @PathVariable("id") String idRef,
            @ModelAttribute RoomDTO room,
            HttpSession session,
            RedirectAttributes redirectAttributes) {
        Long id = idCodec().decodeBranchOrThrow(idRef);
        if (!hasBranchAccess(session, id)) {
            redirectAttributes.addFlashAttribute("errorMessage", "Bạn chỉ có quyền quản lý phòng khám thuộc cơ sở của mình.");
            return "redirect:/admin/branches";
        }

        return handle(id, redirectAttributes, "Đã thêm phòng khám.",
                () -> roomService.createRoom(id, room), "pane-map");
    }

    @PostMapping("/{id}/rooms/{roomId}/update")
    public String updateRoom(
            @PathVariable("id") String idRef,
            @PathVariable Long roomId,
            @ModelAttribute RoomDTO room,
            HttpSession session,
            RedirectAttributes redirectAttributes) {
        Long id = idCodec().decodeBranchOrThrow(idRef);
        if (!hasBranchAccess(session, id)) {
            redirectAttributes.addFlashAttribute("errorMessage", "Bạn chỉ có quyền quản lý phòng khám thuộc cơ sở của mình.");
            return "redirect:/admin/branches";
        }

        return handle(id, redirectAttributes, "Đã cập nhật phòng khám.",
                () -> roomService.updateRoom(id, roomId, room), "pane-map");
    }

    @PostMapping("/{id}/rooms/{roomId}/delete")
    public String deleteRoom(
            @PathVariable("id") String idRef,
            @PathVariable Long roomId,
            HttpSession session,
            RedirectAttributes redirectAttributes) {
        Long id = idCodec().decodeBranchOrThrow(idRef);
        if (!hasBranchAccess(session, id)) {
            redirectAttributes.addFlashAttribute("errorMessage", "Bạn chỉ có quyền quản lý phòng khám thuộc cơ sở của mình.");
            return "redirect:/admin/branches";
        }

        return handle(id, redirectAttributes, "Đã xóa phòng khám.",
                () -> roomService.deleteRoom(id, roomId), "pane-map");
    }

    // ===================== GHẾ NHA =====================

    @PostMapping("/{id}/chairs")
    public String createChair(
            @PathVariable("id") String idRef,
            @ModelAttribute DentalChairDTO chair,
            HttpSession session,
            RedirectAttributes redirectAttributes) {
        Long id = idCodec().decodeBranchOrThrow(idRef);
        if (!hasBranchAccess(session, id)) {
            redirectAttributes.addFlashAttribute("errorMessage", "Bạn chỉ có quyền quản lý ghế nha thuộc cơ sở của mình.");
            return "redirect:/admin/branches";
        }

        return handle(id, redirectAttributes, "Đã thêm ghế nha.",
                () -> chairService.createChair(id, chair), "pane-map");
    }

    @PostMapping("/{id}/chairs/{chairId}/update")
    public String updateChair(
            @PathVariable("id") String idRef,
            @PathVariable Long chairId,
            @ModelAttribute DentalChairDTO chair,
            HttpSession session,
            RedirectAttributes redirectAttributes) {
        Long id = idCodec().decodeBranchOrThrow(idRef);
        if (!hasBranchAccess(session, id)) {
            redirectAttributes.addFlashAttribute("errorMessage", "Bạn chỉ có quyền quản lý ghế nha thuộc cơ sở của mình.");
            return "redirect:/admin/branches";
        }

        return handle(id, redirectAttributes, "Đã cập nhật ghế nha.",
                () -> chairService.updateChair(id, chairId, chair), "pane-map");
    }

    // Đổi nhanh trạng thái ghế: AVAILABLE / IN_USE / MAINTENANCE.
    @PostMapping("/{id}/chairs/{chairId}/status")
    public String updateChairStatus(
            @PathVariable("id") String idRef,
            @PathVariable Long chairId,
            @RequestParam ChairStatus status,
            HttpSession session,
            RedirectAttributes redirectAttributes) {
        Long id = idCodec().decodeBranchOrThrow(idRef);
        if (!hasBranchAccess(session, id)) {
            redirectAttributes.addFlashAttribute("errorMessage", "Bạn chỉ có quyền quản lý ghế nha thuộc cơ sở của mình.");
            return "redirect:/admin/branches";
        }

        return handle(id, redirectAttributes, "Đã đổi trạng thái ghế.",
                () -> chairService.updateChairStatus(id, chairId, status), "pane-map");
    }

    @PostMapping("/{id}/chairs/{chairId}/delete")
    public String deleteChair(
            @PathVariable("id") String idRef,
            @PathVariable Long chairId,
            HttpSession session,
            RedirectAttributes redirectAttributes) {
        Long id = idCodec().decodeBranchOrThrow(idRef);
        if (!hasBranchAccess(session, id)) {
            redirectAttributes.addFlashAttribute("errorMessage", "Bạn chỉ có quyền quản lý ghế nha thuộc cơ sở của mình.");
            return "redirect:/admin/branches";
        }

        return handle(id, redirectAttributes, "Đã xóa ghế nha.",
                () -> chairService.deleteChair(id, chairId), "pane-map");
    }

    // Chạy thao tác, gắn thông báo thành công/lỗi rồi quay lại trang chi tiết chi nhánh.
    private String handle(Long branchId, RedirectAttributes redirectAttributes,
                          String successMessage, Runnable action) {
        return handle(branchId, redirectAttributes, successMessage, action, null);
    }

    private String handle(Long branchId, RedirectAttributes redirectAttributes,
                          String successMessage, Runnable action, String targetTabPane) {
        try {
            action.run();
            redirectAttributes.addFlashAttribute("successMessage", successMessage);
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        } catch (DataIntegrityViolationException ex) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    "Không thể thực hiện thao tác vì dữ liệu đang được liên kết với lượt khám, lịch hẹn hoặc phân công khác.");
        }
        String encodedBranchId = idCodec().encodeBranch(branchId);
        if (targetTabPane != null && !targetTabPane.isBlank()) {
            redirectAttributes.addFlashAttribute("activeTabPane", targetTabPane);
            return "redirect:/admin/branches/" + encodedBranchId + "#" + targetTabPane;
        }
        return "redirect:/admin/branches/" + encodedBranchId;
    }
}
