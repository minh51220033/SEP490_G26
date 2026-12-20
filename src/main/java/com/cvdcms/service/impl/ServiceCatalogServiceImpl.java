package com.cvdcms.service.impl;

import com.cvdcms.DTO.ServiceCategoryDTO;
import com.cvdcms.DTO.ServiceCreateDTO;
import com.cvdcms.DTO.ServiceTechnicalConfigDTO;
import com.cvdcms.DTO.ServiceUpdateDTO;
import com.cvdcms.entity.Service;
import com.cvdcms.entity.enums.ServiceStatus;
import com.cvdcms.entity.enums.ServiceType;
import com.cvdcms.repository.ServiceRepository;
import com.cvdcms.service.ServiceCatalogService;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.DataIntegrityViolationException;

import tools.jackson.databind.ObjectMapper;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.HashSet;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.safety.Safelist;

/**
 * [Phân hệ]: Danh mục dịch vụ & Nhóm dịch vụ
 * [Vai trò]: Service triển khai toàn bộ nghiệp vụ quản lý nhóm dịch vụ, dịch vụ/sản phẩm, cấu hình kỹ thuật cận lâm sàng, làm sạch nội dung mô tả HTML, quản lý ảnh và tra cứu bảng giá công khai.
 */
@org.springframework.stereotype.Service
@Transactional(readOnly = true)
public class ServiceCatalogServiceImpl
        implements ServiceCatalogService {

    private final ServiceRepository serviceRepository;
    private final Validator validator;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Map<String, ServiceCategoryDTO> emptyCategoryStore = new ConcurrentHashMap<>();
    private final AtomicLong fallbackCategoryIdSeq = new AtomicLong(10000L);

    public ServiceCatalogServiceImpl(
            ServiceRepository serviceRepository,
            Validator validator
    ) {
        this.serviceRepository = serviceRepository;
        this.validator = validator;
    }

    // =====================================================
    // 1. NHÓM DANH MỤC DỊCH VỤ
    // =====================================================

    private List<ServiceCategoryDTO> buildCategoriesFromServices() {
        Map<String, ServiceCategoryDTO> byCode = new LinkedHashMap<>();
        for (Service s : serviceRepository.findAll()) {
            ServiceCategoryDTO cat = s.getCategory();
            if (cat != null && cat.getCategoryCode() != null) {
                String codeKey = cat.getCategoryCode().trim().toUpperCase(Locale.ROOT);
                byCode.putIfAbsent(codeKey, cat);
                emptyCategoryStore.remove(codeKey);
            }
        }
        for (Map.Entry<String, ServiceCategoryDTO> entry : emptyCategoryStore.entrySet()) {
            byCode.putIfAbsent(entry.getKey(), entry.getValue());
        }
        return byCode.values().stream()
                .sorted(Comparator
                        .comparingInt((ServiceCategoryDTO c) -> c.getDisplayOrder() != null ? c.getDisplayOrder() : 0)
                        .thenComparing(c -> c.getCategoryName() != null ? c.getCategoryName() : "", String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /**
     * [Chức năng]: Lấy toàn bộ danh sách nhóm dịch vụ trong hệ thống sắp xếp theo thứ tự hiển thị và tên nhóm tăng dần.
     * [Mục đích]: Cung cấp dữ liệu cho trang quản trị danh sách nhóm dịch vụ và bộ lọc quản trị.
     */
    @Override
    public List<ServiceCategoryDTO> getAllCategories() {
        return buildCategoriesFromServices();
    }

    /**
     * [Chức năng]: Lấy danh sách các nhóm dịch vụ đang hoạt động (isActive = true) sắp xếp theo thứ tự hiển thị và tên tăng dần.
     * [Mục đích]: Phục vụ form tạo mới dịch vụ và hiển thị danh mục lọc trên cổng tra cứu dịch vụ công khai.
     */
    @Override
    public List<ServiceCategoryDTO> getActiveCategories() {
        return buildCategoriesFromServices().stream()
                .filter(c -> Boolean.TRUE.equals(c.getIsActive()))
                .toList();
    }

    /**
     * [Chức năng]: Tra cứu thông tin chi tiết một nhóm dịch vụ theo ID.
     * [Mục đích]: Ủy quyền cho requireCategory để kiểm tra ID hợp lệ và ném ngoại lệ nếu không tìm thấy nhóm.
     */
    @Override
    public ServiceCategoryDTO getCategoryById(Long categoryId) {
        return requireCategory(categoryId);
    }

    /**
     * [Chức năng]: Tạo mới một nhóm dịch vụ và lưu vào danh mục nhóm dịch vụ.
     * [Mục đích]: Xác thực DTO đầu vào, chuẩn hóa mã nhóm viết hoa, kiểm tra không trùng mã (không phân biệt hoa thường) rồi lưu nhóm mới.
     */
    @Override
    @Transactional
    public void createCategory(ServiceCategoryDTO dto) {
        validateInput(dto);

        String categoryCode = normalizeCode(dto.getCategoryCode());

        List<ServiceCategoryDTO> existing = buildCategoriesFromServices();
        boolean duplicate = existing.stream()
                .anyMatch(c -> c.getCategoryCode() != null && c.getCategoryCode().equalsIgnoreCase(categoryCode));
        if (duplicate) {
            throw new IllegalArgumentException(
                    "Mã nhóm dịch vụ đã tồn tại."
            );
        }

        final long baseSyntheticId = ((long) (categoryCode.hashCode() & 0x7fffffff)) + 1L;
        long syntheticId = existing.stream().anyMatch(c -> Objects.equals(c.getCategoryId(), baseSyntheticId))
                ? fallbackCategoryIdSeq.getAndIncrement()
                : baseSyntheticId;

        ServiceCategoryDTO category = new ServiceCategoryDTO();
        category.setCategoryId(syntheticId);
        category.setCategoryCode(categoryCode);
        category.setCategoryName(dto.getCategoryName().trim());
        category.setCategoryType(dto.getCategoryType());
        category.setDisplayOrder(dto.getDisplayOrder());
        category.setIsActive(dto.getIsActive());

        emptyCategoryStore.put(categoryCode, category);
    }

    /**
     * [Chức năng]: Cập nhật thông tin của một nhóm dịch vụ hiện có theo ID.
     * [Mục đích]: Kiểm tra hợp lệ DTO, chống trùng mã với nhóm khác và chặn đổi loại nhóm (categoryType) nếu nhóm đang chứa dịch vụ con để bảo toàn tính nhất quán dữ liệu.
     */
    @Override
    @Transactional
    public void updateCategory(
            Long categoryId,
            ServiceCategoryDTO dto
    ) {
        validateInput(dto);

        ServiceCategoryDTO category = requireCategory(categoryId);
        String oldCode = category.getCategoryCode();
        String categoryCode = normalizeCode(dto.getCategoryCode());

        boolean duplicateCode = buildCategoriesFromServices().stream()
                .anyMatch(c -> !Objects.equals(c.getCategoryId(), categoryId)
                        && c.getCategoryCode() != null
                        && c.getCategoryCode().equalsIgnoreCase(categoryCode));

        if (duplicateCode) {
            throw new IllegalArgumentException(
                    "Mã nhóm dịch vụ đã được nhóm khác sử dụng."
            );
        }

        List<Service> existingServices = oldCode != null
                ? serviceRepository.findByCategoryCodeOrderByServiceNameAsc(oldCode)
                : List.of();

        boolean categoryTypeChanged = !Objects.equals(
                category.getCategoryType(),
                dto.getCategoryType()
        );

        if (categoryTypeChanged && !existingServices.isEmpty()) {
            throw new IllegalArgumentException(
                    "Không thể đổi loại nhóm khi nhóm đã có dịch vụ."
            );
        }

        category.setCategoryCode(categoryCode);
        category.setCategoryName(dto.getCategoryName().trim());
        category.setCategoryType(dto.getCategoryType());
        category.setDisplayOrder(dto.getDisplayOrder());
        category.setIsActive(dto.getIsActive());

        if (oldCode != null) {
            emptyCategoryStore.remove(oldCode.toUpperCase(Locale.ROOT));
        }
        if (existingServices.isEmpty()) {
            emptyCategoryStore.put(categoryCode, category);
        } else {
            for (Service s : existingServices) {
                s.setCategory(category);
            }
            serviceRepository.saveAll(existingServices);
        }
    }

    /**
     * [Chức năng]: Đảo trạng thái kích hoạt (bật/tắt) của một nhóm dịch vụ theo ID.
     * [Mục đích]: Cho phép quản trị viên ngừng sử dụng hoặc kích hoạt lại nhóm dịch vụ mà không làm mất lịch sử dịch vụ liên quan.
     */
    @Override
    @Transactional
    public void toggleCategoryStatus(Long categoryId) {
        ServiceCategoryDTO category = requireCategory(categoryId);

        category.setIsActive(
                !Boolean.TRUE.equals(category.getIsActive())
        );

        List<Service> existingServices = category.getCategoryCode() != null
                ? serviceRepository.findByCategoryCodeOrderByServiceNameAsc(category.getCategoryCode())
                : List.of();
        if (existingServices.isEmpty()) {
            if (category.getCategoryCode() != null) {
                emptyCategoryStore.put(category.getCategoryCode().toUpperCase(Locale.ROOT), category);
            }
        } else {
            for (Service s : existingServices) {
                s.setCategory(category);
            }
            serviceRepository.saveAll(existingServices);
        }
    }

    /**
     * [Chức năng]: Xóa vĩnh viễn một nhóm dịch vụ theo ID khi chưa có dịch vụ con và chưa bị tham chiếu.
     * [Mục đích]: Chặn xóa nếu tồn tại dịch vụ thuộc nhóm.
     */
    @Override
    @Transactional
    public void deleteCategory(Long categoryId) {
        if (categoryId == null || categoryId <= 0) {
            throw new IllegalArgumentException("ID nhóm dịch vụ không hợp lệ.");
        }

        ServiceCategoryDTO category = requireCategory(categoryId);

        if ((category.getCategoryCode() != null && serviceRepository.existsByCategoryCode(category.getCategoryCode()))
                || serviceRepository.existsByCategory_CategoryId(categoryId)) {
            throw new IllegalArgumentException(
                    "Không thể xóa nhóm vì nhóm đang chứa dịch vụ. "
                            + "Vui lòng chuyển dịch vụ sang nhóm khác hoặc ngừng sử dụng nhóm."
            );
        }

        if (category.getCategoryCode() != null) {
            emptyCategoryStore.remove(category.getCategoryCode().toUpperCase(Locale.ROOT));
        }
    }

    // =====================================================
    // 2. TRA CỨU DỊCH VỤ
    // =====================================================

    /**
     * [Chức năng]: Lấy toàn bộ danh sách dịch vụ và sản phẩm trong hệ thống sắp xếp theo tên tăng dần.
     * [Mục đích]: Cung cấp dữ liệu tổng hợp thống kê số lượng dịch vụ, sản phẩm và trạng thái trên trang quản trị danh mục.
     */
    @Override
    public List<Service> getAllServices() {
        return serviceRepository
                .findAllByOrderByServiceNameAsc();
    }

    /**
     * [Chức năng]: Lấy danh sách dịch vụ thuộc một nhóm dịch vụ cụ thể sắp xếp theo tên tăng dần.
     * [Mục đích]: Kiểm tra nhóm tồn tại qua requireCategory trước khi truy vấn danh sách dịch vụ con của nhóm đó.
     */
    @Override
    public List<Service> getServicesByCategory(Long categoryId) {
        requireCategory(categoryId);

        return serviceRepository
                .findByCategory_CategoryIdOrderByServiceNameAsc(
                        categoryId
                );
    }

    /**
     * [Chức năng]: Tra cứu thực thể dịch vụ theo ID.
     * [Mục đích]: Ủy quyền cho requireService để kiểm tra ID hợp lệ và ném ngoại lệ khi không tồn tại bản ghi.
     */
    @Override
    public Service getServiceById(Long serviceId) {
        return requireService(serviceId);
    }

    /**
     * [Chức năng]: Lấy dữ liệu dịch vụ hiện tại và ánh xạ sang ServiceUpdateDTO để đổ lên biểu mẫu chỉnh sửa.
     * [Mục đích]: Nạp đầy đủ thông tin giá, thời lượng 3 pha, cấu hình ghế/phòng, ảnh đại diện và làm sạch HTML mô tả trước khi hiển thị form sửa.
     */
    @Override
    public ServiceUpdateDTO getServiceUpdateForm(Long serviceId) {
        Service service = requireService(serviceId);

        ServiceUpdateDTO dto = new ServiceUpdateDTO();

        Long canonicalCategoryId = service.getCategory() != null ? service.getCategory().getCategoryId() : null;
        if (service.getCategoryCode() != null) {
            canonicalCategoryId = buildCategoriesFromServices().stream()
                    .filter(c -> c.getCategoryCode() != null && c.getCategoryCode().equalsIgnoreCase(service.getCategoryCode()))
                    .map(ServiceCategoryDTO::getCategoryId)
                    .findFirst()
                    .orElse(canonicalCategoryId);
        }
        dto.setCategoryId(canonicalCategoryId);
        dto.setServiceName(service.getServiceName());
        dto.setServiceType(service.getServiceType());
        dto.setUnit(service.getUnit());
        dto.setBasePrice(service.getBasePrice());
        dto.setSurchargeAmount(service.getSurchargeAmount());
        dto.setRequiresTooth(service.getRequiresTooth());
        dto.setIsBookableOnline(service.getIsBookableOnline());
        dto.setWarrantyMonths(service.getWarrantyMonths());
        dto.setEstimatedDurationMinutes(service.getEstimatedDurationMinutes());
        dto.setPreparationDurationMinutes(service.getPreparationDurationMinutes());
        dto.setProcedureDurationMinutes(service.getProcedureDurationMinutes());
        dto.setTurnoverDurationMinutes(service.getTurnoverDurationMinutes());
        dto.setRequiresChair(service.getRequiresChair());
        dto.setIsRoomExclusive(service.getIsRoomExclusive());
        dto.setDoctorRequiredInPrep(service.getDoctorRequiredInPrep());
        dto.setDoctorRequiredInTurnover(service.getDoctorRequiredInTurnover());
        dto.setAllowSameVisit(!Boolean.FALSE.equals(service.getAllowSameVisit()));
        dto.setDescription(sanitizeDescription(service.getDescription()));
        dto.setImageUrl(service.getImageUrl());
        dto.setStatus(service.getStatus());

        return dto;
    }

    // =====================================================
    // 3. THÊM DỊCH VỤ
    // =====================================================

    /**
     * [Chức năng]: Tạo mới một dịch vụ hoặc sản phẩm vào danh mục dịch vụ.
     * [Mục đích]: Kiểm tra validation DTO, chống trùng mã dịch vụ, xác minh nhóm cha đang hoạt động và khớp loại dịch vụ, áp dụng thời lượng 3 pha, làm sạch HTML mô tả và xác thực tệp ảnh đại diện trước khi lưu.
     */
    @Override
    @Transactional
    public void createService(ServiceCreateDTO dto) {
        validateInput(dto);

        String serviceCode = normalizeCode(dto.getServiceCode());

        if (serviceRepository.existsByServiceCodeIgnoreCase(
                serviceCode
        )) {
            throw new IllegalArgumentException(
                    "Mã dịch vụ đã tồn tại."
            );
        }

        ServiceCategoryDTO category = requireCategory(
                dto.getCategoryId()
        );

        if (!Boolean.TRUE.equals(category.getIsActive())) {
            throw new IllegalArgumentException(
                    "Không thể thêm dịch vụ vào nhóm đã ngừng sử dụng."
            );
        }

        validateCategoryType(category, dto.getServiceType());

        Service service = new Service();

        service.setCategory(category);
        service.setServiceCode(serviceCode);
        service.setServiceName(dto.getServiceName().trim());
        service.setServiceType(dto.getServiceType());
        service.setUnit(dto.getUnit().trim());

        service.setBasePrice(dto.getBasePrice());
        service.setSurchargeAmount(dto.getSurchargeAmount());

        service.setRequiresTooth(dto.getRequiresTooth());
        service.setIsParaclinical(
                isParaclinicalType(dto.getServiceType())
        );

        String validatedImageUrl = validateAndNormalizeImageUrl(dto.getImageUrl());

        service.setIsBookableOnline(dto.getIsBookableOnline());
        service.setWarrantyMonths(dto.getWarrantyMonths());
        applyThreePhaseDurations(
                service,
                dto.getPreparationDurationMinutes(),
                dto.getProcedureDurationMinutes(),
                dto.getTurnoverDurationMinutes(),
                dto.getEstimatedDurationMinutes(),
                30
        );
        service.setRequiresChair(dto.getRequiresChair() != null
                ? dto.getRequiresChair()
                : dto.getServiceType() != ServiceType.XRAY);
        service.setIsRoomExclusive(Boolean.TRUE.equals(dto.getIsRoomExclusive()));
        service.setDoctorRequiredInPrep(Boolean.TRUE.equals(dto.getDoctorRequiredInPrep()));
        service.setDoctorRequiredInTurnover(Boolean.TRUE.equals(dto.getDoctorRequiredInTurnover()));
        service.setAllowSameVisit(dto.getAllowSameVisit() == null || dto.getAllowSameVisit());
        service.setDescription(sanitizeDescription(dto.getDescription()));
        service.setImageUrl(validatedImageUrl);
        service.setStatus(dto.getStatus());

        serviceRepository.save(service);
    }

    // =====================================================
    // 4. SỬA DỊCH VỤ VÀ GIÁ
    // =====================================================

    /**
     * [Chức năng]: Cập nhật thông tin, đơn giá, thời lượng và hình ảnh của một dịch vụ hiện có (giữ nguyên mã dịch vụ và cấu hình kỹ thuật).
     * [Mục đích]: Xác thực nhóm danh mục khớp loại dịch vụ, không cho kích hoạt hoặc chuyển dịch vụ vào nhóm đã tắt, chặn chuyển khỏi loại cận lâm sàng khi còn mẫu kết quả JSON, làm sạch HTML mô tả và dọn tệp ảnh cũ không còn dùng.
     */
    @Override
    @Transactional
    public void updateService(
            Long serviceId,
            ServiceUpdateDTO dto
    ) {
        validateInput(dto);

        Service service = requireService(serviceId);
        ServiceCategoryDTO category = requireCategory(
                dto.getCategoryId()
        );

        validateCategoryType(category, dto.getServiceType());

        boolean categoryChanged = !Objects.equals(
                service.getCategory().getCategoryId(),
                category.getCategoryId()
        );

        if (!Boolean.TRUE.equals(category.getIsActive())) {
            // Cho phép chỉnh sửa dịch vụ INACTIVE đang ở nhóm cũ.
            // Không cho chuyển sang nhóm đã ngừng sử dụng
            // hoặc để dịch vụ ACTIVE trong nhóm đó.
            if (categoryChanged
                    || dto.getStatus() == ServiceStatus.ACTIVE) {
                throw new IllegalArgumentException(
                        "Nhóm đã ngừng sử dụng. Vui lòng chọn nhóm đang hoạt động "
                                + "hoặc giữ dịch vụ ở trạng thái ngừng sử dụng."
                );
            }
        }

        boolean paraclinical = isParaclinicalType(
                dto.getServiceType()
        );

        if (!paraclinical
                && blankToNull(service.getResultTemplateJson()) != null) {
            throw new IllegalArgumentException(
                    "Vui lòng xóa mẫu kết quả cận lâm sàng tại phần cấu hình "
                            + "trước khi chuyển sang loại dịch vụ này."
            );
        }

        service.setCategory(category);

        // Không cập nhật serviceCode.
        service.setServiceName(dto.getServiceName().trim());
        service.setServiceType(dto.getServiceType());
        service.setUnit(dto.getUnit().trim());

        service.setBasePrice(dto.getBasePrice());
        service.setSurchargeAmount(dto.getSurchargeAmount());

        service.setRequiresTooth(dto.getRequiresTooth());
        service.setIsParaclinical(paraclinical);
        service.setIsBookableOnline(dto.getIsBookableOnline());

        String oldImageUrl = service.getImageUrl();
        String newImageUrl = validateAndNormalizeImageUrl(dto.getImageUrl());

        service.setWarrantyMonths(dto.getWarrantyMonths());
        applyThreePhaseDurations(
                service,
                dto.getPreparationDurationMinutes(),
                dto.getProcedureDurationMinutes(),
                dto.getTurnoverDurationMinutes(),
                dto.getEstimatedDurationMinutes(),
                service.getEstimatedDurationMinutes()
        );
        if (dto.getRequiresChair() != null) {
            service.setRequiresChair(dto.getRequiresChair());
        }
        if (dto.getIsRoomExclusive() != null) {
            service.setIsRoomExclusive(dto.getIsRoomExclusive());
        }
        if (dto.getDoctorRequiredInPrep() != null) {
            service.setDoctorRequiredInPrep(dto.getDoctorRequiredInPrep());
        }
        if (dto.getDoctorRequiredInTurnover() != null) {
            service.setDoctorRequiredInTurnover(dto.getDoctorRequiredInTurnover());
        }
        if (dto.getAllowSameVisit() != null) {
            service.setAllowSameVisit(dto.getAllowSameVisit());
        }
        service.setDescription(sanitizeDescription(dto.getDescription()));
        service.setImageUrl(newImageUrl);
        service.setStatus(dto.getStatus());

        // Giữ nguyên cấu hình kỹ thuật.
        // Cấu hình đó được cập nhật bằng method riêng.
        serviceRepository.save(service);

        if (oldImageUrl != null && !Objects.equals(oldImageUrl, newImageUrl)) {
            cleanupUnusedServiceImage(oldImageUrl, serviceId);
        }
    }

    // =====================================================
    // 5. BẬT / TẮT DỊCH VỤ
    // =====================================================

    /**
     * [Chức năng]: Chuyển đổi trạng thái dịch vụ giữa ACTIVE và INACTIVE.
     * [Mục đích]: Khi kích hoạt lại dịch vụ, kiểm tra nhóm cha phải đang hoạt động trước khi chuyển sang ACTIVE và lưu thay đổi.
     */
    @Override
    @Transactional
    public void toggleServiceStatus(Long serviceId) {
        Service service = requireService(serviceId);

        if (service.getStatus() == ServiceStatus.ACTIVE) {
            service.setStatus(ServiceStatus.INACTIVE);
        } else {
            if (!Boolean.TRUE.equals(
                    service.getCategory().getIsActive()
            )) {
                throw new IllegalArgumentException(
                        "Không thể kích hoạt dịch vụ vì nhóm đã ngừng sử dụng."
                );
            }

            service.setStatus(ServiceStatus.ACTIVE);
        }

        serviceRepository.save(service);
    }

    /**
     * [Chức năng]: Xóa vĩnh viễn một dịch vụ theo ID khi chưa phát sinh tham chiếu trong lịch hẹn, điều trị, hóa đơn hoặc cấu hình liên quan.
     * [Mục đích]: Khóa bản ghi qua findForDeletion, kiểm tra hasUsageReferences, xóa bản ghi khỏi cơ sở dữ liệu và dọn tệp ảnh đại diện không còn sử dụng.
     */
    @Override
    @Transactional
    public void deleteService(Long serviceId) {
        if (serviceId == null || serviceId <= 0) {
            throw new IllegalArgumentException("ID dịch vụ không hợp lệ.");
        }

        Service service = serviceRepository.findForDeletion(serviceId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Không tìm thấy dịch vụ."
                ));

        if (serviceRepository.hasUsageReferences(serviceId) != 0) {
            throw new IllegalArgumentException(
                    "Không thể xóa dịch vụ vì dữ liệu đang được sử dụng "
                            + "trong lịch hẹn, điều trị, hóa đơn hoặc cấu hình liên quan. "
                            + "Vui lòng ngừng sử dụng dịch vụ."
            );
        }

        String oldImageUrl = service.getImageUrl();
        try {
            serviceRepository.delete(service);
            serviceRepository.flush();
            if (oldImageUrl != null) {
                cleanupUnusedServiceImage(oldImageUrl, serviceId);
            }
        } catch (DataIntegrityViolationException ex) {
            // Khóa ngoại là lớp kiểm tra cuối cùng nếu xuất hiện liên kết khác.
            throw new IllegalArgumentException(
                    "Không thể xóa dịch vụ vì dữ liệu đang được sử dụng. "
                            + "Vui lòng ngừng sử dụng dịch vụ.", ex
            );
        }
    }

    // =====================================================
    // 6. CẤU HÌNH KẾT QUẢ VÀ YÊU CẦU KỸ THUẬT
    // =====================================================

    /**
     * [Chức năng]: Lấy cấu hình mẫu kết quả cận lâm sàng (JSON) và yêu cầu kỹ thuật của một dịch vụ.
     * [Mục đích]: Cung cấp dữ liệu ServiceTechnicalConfigDTO cho màn hình thiết lập cấu hình kỹ thuật dịch vụ.
     */
    @Override
    public ServiceTechnicalConfigDTO getServiceTechnicalConfig(
            Long serviceId
    ) {
        Service service = requireService(serviceId);

        ServiceTechnicalConfigDTO dto =
                new ServiceTechnicalConfigDTO();

        dto.setResultTemplateJson(
                service.getResultTemplateJson()
        );

        dto.setTechnicalRequirements(
                service.getTechnicalRequirements()
        );

        return dto;
    }

    /**
     * [Chức năng]: Lưu cập nhật mẫu kết quả cận lâm sàng (JSON) và yêu cầu kỹ thuật cho dịch vụ mà không ảnh hưởng đến giá hay trạng thái.
     * [Mục đích]: Xác thực cấu trúc JSON của resultTemplateJson qua validateResultTemplateJson và đảm bảo chỉ cho phép gán mẫu kết quả cho dịch vụ thuộc nhóm cận lâm sàng (LAB, XRAY).
     */
    @Override
    @Transactional
    public void updateServiceTechnicalConfig(
            Long serviceId,
            ServiceTechnicalConfigDTO dto
    ) {
        validateInput(dto);

        Service service = requireService(serviceId);

        String resultTemplateJson = validateResultTemplateJson(
                dto.getResultTemplateJson()
        );

        if (resultTemplateJson != null
                && !isParaclinicalType(service.getServiceType())) {
            throw new IllegalArgumentException(
                    "Mẫu kết quả cận lâm sàng chỉ áp dụng cho xét nghiệm và X-Ray."
            );
        }

        service.setResultTemplateJson(resultTemplateJson);

        service.setTechnicalRequirements(
                blankToNull(dto.getTechnicalRequirements())
        );

        // Không cập nhật giá, tên hoặc trạng thái tại đây.
        serviceRepository.save(service);
    }

    // =====================================================
    // 7. BẢNG GIÁ CÔNG KHAI

    /**
     * [Chức năng]: Lấy chi tiết một dịch vụ công khai theo ID cho cổng bệnh nhân.
     * [Mục đích]: Chỉ trả về dịch vụ khi tồn tại, có trạng thái ACTIVE và thuộc nhóm dịch vụ đang hoạt động; ngược lại ném IllegalArgumentException.
     */
    @Override
    public Service getPublicServiceById(Long serviceId) {
        if (serviceId == null || serviceId <= 0) {
            throw new IllegalArgumentException("ID dịch vụ không hợp lệ.");
        }
        Service service = serviceRepository.findById(serviceId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy dịch vụ."));
        if (service.getStatus() != ServiceStatus.ACTIVE
                || service.getCategory() == null
                || !Boolean.TRUE.equals(service.getCategory().getIsActive())) {
            throw new IllegalArgumentException("Dịch vụ hiện không còn cung cấp công khai.");
        }
        return service;
    }
    // =====================================================

    /**
     * [Chức năng]: Lấy toàn bộ danh sách dịch vụ đang hoạt động thuộc các nhóm đang mở cho bảng giá công khai.
     * [Mục đích]: Cung cấp danh mục dịch vụ công khai mặc định sắp xếp theo tên tăng dần.
     */
    @Override
    public List<Service> getPublicServices() {
        return serviceRepository
                .findByStatusAndCategory_IsActiveTrueOrderByServiceNameAsc(
                        ServiceStatus.ACTIVE
                );
    }

    /**
     * [Chức năng]: Lấy danh sách dịch vụ công khai đang hoạt động có lọc theo nhóm dịch vụ và loại dịch vụ.
     * [Mục đích]: Hỗ trợ lọc bảng giá công khai khi người dùng chọn nhóm hoặc loại dịch vụ cụ thể.
     */
    @Override
    public List<Service> getPublicServices(
            Long categoryId,
            ServiceType serviceType
    ) {
        return serviceRepository
                .findPublicServices(
                        ServiceStatus.ACTIVE,
                        categoryId,
                        serviceType
                );
    }

    /**
     * [Chức năng]: Tìm kiếm danh sách dịch vụ công khai theo nhóm dịch vụ, loại dịch vụ và từ khóa.
     * [Mục đích]: Chuẩn hóa và thoát ký tự đại diện SQL (!, %, _) trên từ khóa trước khi truy vấn ServiceRepository.searchPublicServices cho cổng tra cứu bệnh nhân.
     */
    @Override
    public List<Service> getPublicServices(
            Long categoryId,
            ServiceType serviceType,
            String keyword
    ) {
        String searchKeyword = keyword == null ? "" : keyword.trim();

        // Tìm ký tự % và _ như nội dung nhập, không coi là ký tự đại diện SQL.
        searchKeyword = searchKeyword.replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");

        return serviceRepository.searchPublicServices(
                ServiceStatus.ACTIVE,
                categoryId,
                serviceType,
                searchKeyword
        );
    }

    // =====================================================
    // 8. CÁC HÀM KIỂM TRA DÙNG CHUNG
    // =====================================================

    /**
     * [Hàm hỗ trợ]: Kiểm tra ID nhóm dịch vụ hợp lệ (> 0) và truy vấn bản ghi ServiceCategoryDTO từ cơ sở dữ liệu, ném IllegalArgumentException nếu không tồn tại.
     */
    private ServiceCategoryDTO requireCategory(Long categoryId) {
        if (categoryId == null || categoryId <= 0) {
            throw new IllegalArgumentException(
                    "ID nhóm dịch vụ không hợp lệ."
            );
        }

        return buildCategoriesFromServices().stream()
                .filter(c -> Objects.equals(c.getCategoryId(), categoryId))
                .findFirst()
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Không tìm thấy nhóm dịch vụ."
                        )
                );
    }

    /**
     * [Hàm hỗ trợ]: Kiểm tra ID dịch vụ hợp lệ (> 0) và truy vấn bản ghi Service từ cơ sở dữ liệu, ném IllegalArgumentException nếu không tồn tại.
     */
    private Service requireService(Long serviceId) {
        if (serviceId == null || serviceId <= 0) {
            throw new IllegalArgumentException(
                    "ID dịch vụ không hợp lệ."
            );
        }

        return serviceRepository.findById(serviceId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Không tìm thấy dịch vụ."
                        )
                );
    }

    /**
     * [Hàm hỗ trợ]: Thực thi Bean Validation (Jakarta Validator) cho DTO đầu vào và ném IllegalArgumentException với thông báo lỗi đầu tiên nếu vi phạm.
     */
    private void validateInput(Object dto) {
        if (dto == null) {
            throw new IllegalArgumentException(
                    "Dữ liệu gửi lên không hợp lệ."
            );
        }

        Set<ConstraintViolation<Object>> violations =
                validator.validate(dto);

        if (!violations.isEmpty()) {
            throw new IllegalArgumentException(
                    violations.iterator().next().getMessage()
            );
        }
    }

    /**
     * [Hàm hỗ trợ]: Kiểm tra và gán thời lượng 3 pha (chuẩn bị, thực hiện, bàn giao) cùng tổng thời lượng giữ phòng (5-240 phút) cho thực thể Service.
     */
    private void applyThreePhaseDurations(
            Service service,
            Integer reqPrep,
            Integer reqProc,
            Integer reqTurn,
            Integer reqEstimated,
            Integer fallbackEstimated
    ) {
        boolean hasThreePhase = reqPrep != null || reqProc != null || reqTurn != null;
        if (hasThreePhase) {
            int prep = reqPrep != null ? reqPrep : 0;
            int proc = reqProc != null ? reqProc : validDuration(reqEstimated, fallbackEstimated);
            int turn = reqTurn != null ? reqTurn : 0;
            if (prep < 0 || proc < 1 || turn < 0) {
                throw new IllegalArgumentException("Thời gian chuẩn bị/bàn giao phải >= 0 phút và thời gian thực hiện phải >= 1 phút.");
            }
            int total = prep + proc + turn;
            if (total < 5 || total > 240) {
                throw new IllegalArgumentException("Tổng thời lượng giữ phòng (Chuẩn bị + Thực hiện + Bàn giao) phải từ 5 đến 240 phút.");
            }
            service.setPreparationDurationMinutes(prep);
            service.setProcedureDurationMinutes(proc);
            service.setTurnoverDurationMinutes(turn);
            service.setEstimatedDurationMinutes(total);
        } else {
            int total = validDuration(reqEstimated, fallbackEstimated);
            service.setPreparationDurationMinutes(0);
            service.setProcedureDurationMinutes(total);
            service.setTurnoverDurationMinutes(0);
            service.setEstimatedDurationMinutes(total);
        }
    }

    /**
     * [Hàm hỗ trợ]: Xác thực giá trị thời lượng dự kiến (5-240 phút), sử dụng giá trị fallback hoặc mặc định 30 phút nếu đầu vào null.
     */
    private int validDuration(Integer requested, Integer fallback) {
        int value = requested == null ? (fallback == null ? 30 : fallback) : requested;
        if (value < 5 || value > 240) {
            throw new IllegalArgumentException("Thời lượng dự kiến phải từ 5 đến 240 phút.");
        }
        return value;
    }

    /**
     * [Hàm hỗ trợ]: Đảm bảo loại dịch vụ (serviceType) khớp hoàn toàn với loại của nhóm danh mục (categoryType).
     */
    private void validateCategoryType(
            ServiceCategoryDTO category,
            ServiceType serviceType
    ) {
        if (category.getCategoryType() != serviceType) {
            throw new IllegalArgumentException(
                    "Loại dịch vụ phải trùng với loại của nhóm danh mục."
            );
        }
    }

    /**
     * [Hàm hỗ trợ]: Kiểm tra loại dịch vụ có thuộc nhóm cận lâm sàng (LAB hoặc XRAY) hay không.
     */
    private boolean isParaclinicalType(ServiceType serviceType) {
        return serviceType == ServiceType.LAB
                || serviceType == ServiceType.XRAY
                || serviceType == ServiceType.PARACLINICAL;
    }

    /**
     * [Hàm hỗ trợ]: Phân tích và xác thực cấu trúc JSON mẫu kết quả cận lâm sàng (mảng parameters, mã key không trùng khớp regex, label, type hợp lệ, required, unit và referenceRange).
     */
    private String validateResultTemplateJson(String value) {
        String json = blankToNull(value);

        if (json == null) {
            return null;
        }

        Object parsed;

        try {
            parsed = objectMapper.readValue(json, Object.class);
        } catch (Exception ex) {
            throw new IllegalArgumentException(
                    "Mẫu kết quả không đúng định dạng JSON."
            );
        }

        if (!(parsed instanceof Map<?, ?> root)
                || !(root.get("parameters") instanceof List<?> parameters)) {
            throw new IllegalArgumentException(
                    "Mẫu kết quả phải chứa danh sách thông số."
            );
        }

        Set<String> usedKeys = new HashSet<>();

        for (Object item : parameters) {
            if (!(item instanceof Map<?, ?> parameter)) {
                throw new IllegalArgumentException(
                        "Thông số kết quả không hợp lệ."
                );
            }

            if (!(parameter.get("key") instanceof String key)
                    || !key.matches("^[A-Za-z][A-Za-z0-9_]{0,49}$")) {
                throw new IllegalArgumentException(
                        "Mã thông số phải bắt đầu bằng chữ không dấu, "
                                + "chỉ chứa chữ, số hoặc dấu _, tối đa 50 ký tự."
                );
            }

            if (!usedKeys.add(key.toLowerCase(Locale.ROOT))) {
                throw new IllegalArgumentException(
                        "Mã thông số bị trùng: " + key
                );
            }

            if (!(parameter.get("label") instanceof String label)
                    || label.isBlank()
                    || label.length() > 200) {
                throw new IllegalArgumentException(
                        "Tên thông số phải có nội dung và tối đa 200 ký tự."
                );
            }

            if (!(parameter.get("type") instanceof String type)
                    || !Set.of("TEXT", "NUMBER", "BOOLEAN").contains(type)) {
                throw new IllegalArgumentException(
                        "Kiểu kết quả không hợp lệ."
                );
            }

            if (!(parameter.get("required") instanceof Boolean)) {
                throw new IllegalArgumentException(
                        "Trạng thái bắt buộc của thông số không hợp lệ."
                );
            }

            if (parameter.get("unit") != null
                    && !(parameter.get("unit") instanceof String)) {
                throw new IllegalArgumentException(
                        "Đơn vị thông số phải là văn bản."
                );
            }

            if (parameter.get("referenceRange") != null
                    && !(parameter.get("referenceRange") instanceof String)) {
                throw new IllegalArgumentException(
                        "Giá trị tham chiếu phải là văn bản."
                );
            }
        }

        return parameters.isEmpty() ? null : json;
    }

    /**
     * [Hàm hỗ trợ]: Chuẩn hóa chuỗi mã nghiệp vụ bằng cách cắt khoảng trắng hai đầu và chuyển sang chữ in hoa.
     */
    private String normalizeCode(String value) {
        return value.trim().toUpperCase(Locale.ROOT);
    }

    /**
     * [Hàm hỗ trợ]: Chuyển chuỗi null hoặc chỉ chứa khoảng trắng về null, ngược lại trả về chuỗi đã trim.
     */
    private String blankToNull(String value) {
        return value == null || value.isBlank()
                ? null
                : value.trim();
    }

    /**
     * [Hàm hỗ trợ]: Làm sạch nội dung HTML mô tả dịch vụ bằng Jsoup Safelist, loại bỏ thuộc tính style/href/src chứa mã độc XSS trước khi lưu hoặc hiển thị.
     */
    private String sanitizeDescription(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        Safelist safelist = Safelist.relaxed()
                .addTags(
                        "table", "thead", "tbody", "tfoot", "tr", "th", "td",
                        "figure", "figcaption", "section", "article", "hr", "br", "s", "sub", "sup"
                )
                .addAttributes("img", "src", "alt", "title", "width", "height", "style", "class", "loading")
                .addAttributes("figure", "class", "style")
                .addAttributes("figcaption", "class", "style")
                .addAttributes("p", "class", "style")
                .addAttributes("h1", "class", "style")
                .addAttributes("h2", "class", "style")
                .addAttributes("h3", "class", "style")
                .addAttributes("h4", "class", "style")
                .addAttributes("div", "class", "style")
                .addAttributes("span", "class", "style")
                .addAttributes("table", "class", "style", "border", "cellpadding", "cellspacing")
                .addAttributes("td", "class", "style", "colspan", "rowspan")
                .addAttributes("th", "class", "style", "colspan", "rowspan")
                .addAttributes("a", "href", "title", "target", "rel", "class", "style")
                .preserveRelativeLinks(true);

        String cleaned = Jsoup.clean(value, "https://cvdcms.local", safelist);
        Document doc = Jsoup.parseBodyFragment(cleaned);
        for (Element el : doc.select("[style]")) {
            String style = el.attr("style");
            if (style != null && style.toLowerCase(Locale.ROOT).matches(".*(expression\\s*\\(|javascript\\s*:|vbscript\\s*:|-moz-binding).*")) {
                el.removeAttr("style");
            }
        }
        for (Element el : doc.select("[href], [src]")) {
            for (String attr : new String[]{"href", "src"}) {
                if (el.hasAttr(attr)) {
                    String val = el.attr(attr).trim().toLowerCase(Locale.ROOT);
                    if (val.startsWith("javascript:") || val.startsWith("vbscript:") || val.startsWith("data:text/html")) {
                        el.removeAttr(attr);
                    }
                }
            }
        }
        if (doc.text().replace(" ", "").isBlank() && doc.select("img").isEmpty()) {
            return null;
        }
        return doc.body().html();
    }

    /**
     * [Hàm hỗ trợ]: Xác thực đường dẫn ảnh dịch vụ (/uploads/...), chống path traversal, kiểm tra phần mở rộng hợp lệ và xác minh tệp ảnh vật lý thực sự tồn tại trên đĩa.
     */
    private String validateAndNormalizeImageUrl(String rawImageUrl) {
        String trimmed = blankToNull(rawImageUrl);
        if (trimmed == null) {
            return null;
        }
        if (trimmed.length() > 500) {
            throw new IllegalArgumentException("Đường dẫn ảnh dịch vụ tối đa 500 ký tự.");
        }
        if (!trimmed.startsWith("/uploads/") || trimmed.contains("..") || trimmed.contains("\\\\")) {
            throw new IllegalArgumentException("Đường dẫn ảnh dịch vụ không hợp lệ.");
        }
        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (!(lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") || lower.endsWith(".webp"))) {
            throw new IllegalArgumentException("Định dạng ảnh dịch vụ chỉ chấp nhận JPG, JPEG, PNG hoặc WEBP.");
        }
        String subPath = trimmed.substring("/uploads/".length());
        Path uploadRoot = Paths.get("uploads").toAbsolutePath().normalize();
        Path physicalFile = uploadRoot.resolve(subPath).normalize();
        if (!physicalFile.startsWith(uploadRoot) || !Files.exists(physicalFile) || !Files.isRegularFile(physicalFile)) {
            throw new IllegalArgumentException("Tệp hình ảnh dịch vụ không tồn tại trên hệ thống. Vui lòng tải ảnh lên lại.");
        }
        return trimmed;
    }

    /**
     * [Hàm hỗ trợ]: Xóa tệp ảnh cũ trong thư mục uploads/services khi dịch vụ đổi ảnh hoặc bị xóa nếu không còn dịch vụ nào khác tham chiếu đến đường dẫn đó.
     */
    private void cleanupUnusedServiceImage(String oldImageUrl, Long excludeServiceId) {
        if (oldImageUrl == null || !oldImageUrl.startsWith("/uploads/services/") || oldImageUrl.contains("..")) {
            return;
        }
        boolean stillUsed = excludeServiceId != null
                ? serviceRepository.existsByImageUrlAndServiceIdNot(oldImageUrl, excludeServiceId)
                : serviceRepository.existsByImageUrl(oldImageUrl);
        if (stillUsed) {
            return;
        }
        try {
            String subPath = oldImageUrl.substring("/uploads/".length());
            Path servicesUploadDir = Paths.get("uploads", "services").toAbsolutePath().normalize();
            Path physicalFile = Paths.get("uploads").toAbsolutePath().normalize().resolve(subPath).normalize();
            if (physicalFile.startsWith(servicesUploadDir) && Files.isRegularFile(physicalFile)) {
                Files.deleteIfExists(physicalFile);
            }
        } catch (IOException ignored) {
            // Không làm gián đoạn giao dịch nếu tệp đang bị khóa bởi tiến trình khác
        }
    }



    /**
     * [Chức năng]: Tìm kiếm nhóm dịch vụ trong khu vực quản trị theo từ khóa và trạng thái hoạt động.
     * [Mục đích]: Làm sạch từ khóa và truy vấn ServiceCategoryRepository.searchAdminCategories phục vụ tra cứu nhóm dịch vụ.
     */
    @Override
    public List<ServiceCategoryDTO> searchCategories(String keyword, Boolean isActive) {
        return searchCategories(keyword, null, isActive);
    }

    /**
     * [Chức năng]: Tìm kiếm nhóm dịch vụ trong khu vực quản trị theo từ khóa, loại nhóm dịch vụ và trạng thái hoạt động.
     * [Mục đích]: Phục vụ màn hình quản lý nhóm dịch vụ có bộ lọc mở rộng theo ServiceType.
     */
    @Override
    public List<ServiceCategoryDTO> searchCategories(String keyword, ServiceType categoryType, Boolean isActive) {
        String cleanKeyword = (keyword != null && !keyword.trim().isEmpty())
                ? keyword.trim().toLowerCase(Locale.ROOT)
                : null;
        return buildCategoriesFromServices().stream()
                .filter(c -> categoryType == null
                        || c.getCategoryType() == categoryType
                        || (categoryType == ServiceType.PARACLINICAL && isParaclinicalType(c.getCategoryType())))
                .filter(c -> isActive == null || Objects.equals(c.getIsActive(), isActive))
                .filter(c -> {
                    if (cleanKeyword == null) return true;
                    String name = c.getCategoryName() != null ? c.getCategoryName().toLowerCase(Locale.ROOT) : "";
                    String code = c.getCategoryCode() != null ? c.getCategoryCode().toLowerCase(Locale.ROOT) : "";
                    return name.contains(cleanKeyword) || code.contains(cleanKeyword);
                })
                .toList();
    }

    /**
     * [Chức năng]: Tìm kiếm dịch vụ quản trị theo từ khóa, nhóm dịch vụ và trạng thái.
     * [Mục đích]: Làm sạch từ khóa và gọi ServiceRepository.searchAdminServices trả về danh sách kết quả khớp bộ lọc cơ bản.
     */
    @Override
    public List<Service> searchServices(String keyword, Long categoryId, ServiceStatus status) {
        String cleanKeyword = (keyword != null && !keyword.trim().isEmpty()) ? keyword.trim() : null;
        return serviceRepository.searchAdminServices(cleanKeyword, categoryId, status);
    }

    /**
     * [Chức năng]: Tìm kiếm dịch vụ quản trị theo bộ lọc nâng cao gồm từ khóa, nhóm dịch vụ, trạng thái, loại dịch vụ và phân loại dịch vụ/sản phẩm (itemKind).
     * [Mục đích]: Phục vụ trang danh sách quản trị /admin/services với đầy đủ tiêu chí lọc trước khi phân trang.
     */
    @Override
    public List<Service> searchServices(String keyword, Long categoryId, ServiceStatus status, ServiceType serviceType, String itemKind) {
        String cleanKeyword = (keyword != null && !keyword.trim().isEmpty()) ? keyword.trim() : null;
        String cleanItemKind = (itemKind != null && !itemKind.trim().isEmpty()) ? itemKind.trim() : null;
        return serviceRepository.searchAdminServicesWithFilters(cleanKeyword, categoryId, status, serviceType, cleanItemKind);
    }

    /**
     * [Chức năng]: Tìm kiếm dịch vụ quản trị có hỗ trợ phân trang (Pageable) theo từ khóa, nhóm dịch vụ và trạng thái.
     * [Mục đích]: Cung cấp kết quả dạng Page<Service> trực tiếp từ ServiceRepository.searchAdminServices cho các luồng phân trang ở tầng database.
     */
    @Override
    public org.springframework.data.domain.Page<Service> searchServices(String keyword, Long categoryId, ServiceStatus status, org.springframework.data.domain.Pageable pageable) {
        String cleanKeyword = (keyword != null && !keyword.trim().isEmpty()) ? keyword.trim() : null;
        return serviceRepository.searchAdminServices(cleanKeyword, categoryId, status, pageable);
    }
}
