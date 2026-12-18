package com.cvdcms.entity;

import com.cvdcms.entity.enums.ServiceStatus;
import com.cvdcms.entity.enums.ServiceType;
import com.cvdcms.entity.enums.StepStatus;
import com.cvdcms.entity.enums.StepType;
import com.cvdcms.entity.enums.WorkflowTemplateStatus;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.cvdcms.entity.vo.ServiceClinicalSpecsVO;
import com.cvdcms.entity.vo.ServiceCommercialPolicyVO;
import com.cvdcms.entity.vo.ServiceSchedulingConfigVO;
import com.cvdcms.entity.vo.WorkflowDefinitionVO;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.safety.Safelist;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(
        name = "services",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_services_code", columnNames = "service_code")
        },
        indexes = {
                @Index(name = "idx_services_category_active", columnList = "category_code, is_active"),
                @Index(name = "idx_services_type_bookable", columnList = "service_type, is_bookable_online")
        }
)
@Getter
@Setter
@NoArgsConstructor
public class Service {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "service_id")
    private Long serviceId;

    @Column(name = "category_code", nullable = false, length = 40)
    private String categoryCode = "GENERAL";

    @Column(name = "category_name", nullable = false, length = 120)
    private String categoryName = "Dịch vụ chung";

    @Column(name = "service_code", nullable = false, length = 30, unique = true)
    private String serviceCode;

    @Column(name = "service_name", nullable = false, length = 200)
    private String serviceName;

    @Enumerated(EnumType.STRING)
    @Column(name = "service_type", nullable = false, length = 30)
    private ServiceType serviceType = ServiceType.PROCEDURE;

    @Column(name = "unit", nullable = false, length = 30)
    private String unit = "Lần";

    @Column(name = "base_price", nullable = false, precision = 15, scale = 2)
    private BigDecimal basePrice = BigDecimal.ZERO;

    @Column(name = "requires_tooth", nullable = false)
    private Boolean requiresTooth = false;

    @Column(name = "is_paraclinical", nullable = false)
    private Boolean isParaclinical = false;

    @Column(name = "is_bookable_online", nullable = false)
    private Boolean isBookableOnline = false;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "scheduling_config_json")
    private ServiceSchedulingConfigVO schedulingConfig;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "commercial_policy_json")
    private ServiceCommercialPolicyVO commercialPolicy;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "clinical_specs_json")
    private ServiceClinicalSpecsVO clinicalSpecs;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "workflow_definition_json")
    private WorkflowDefinitionVO workflowDefinition;

    @Column(name = "is_active", nullable = false)
    private Boolean isActive = true;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    // =========================================================================
    // JSON VO Helpers
    // =========================================================================

    @Transient
    public ServiceSchedulingConfigVO getOrCreateSchedulingConfig() {
        if (this.schedulingConfig == null) {
            this.schedulingConfig = new ServiceSchedulingConfigVO();
        }
        return this.schedulingConfig;
    }

    @Transient
    public ServiceCommercialPolicyVO getOrCreateCommercialPolicy() {
        if (this.commercialPolicy == null) {
            this.commercialPolicy = new ServiceCommercialPolicyVO();
        }
        return this.commercialPolicy;
    }

    @Transient
    public ServiceClinicalSpecsVO getOrCreateClinicalSpecs() {
        if (this.clinicalSpecs == null) {
            this.clinicalSpecs = new ServiceClinicalSpecsVO();
        }
        return this.clinicalSpecs;
    }

    // =========================================================================
    // @Transient Compatibility Getters / Setters
    // =========================================================================

    @Transient
    public ServiceStatus getStatus() {
        return Boolean.FALSE.equals(this.isActive) ? ServiceStatus.INACTIVE : ServiceStatus.ACTIVE;
    }

    public void setStatus(ServiceStatus status) {
        this.isActive = (status == null || status == ServiceStatus.ACTIVE);
    }

    @Transient
    public com.cvdcms.DTO.ServiceCategoryDTO getCategory() {
        if (this.categoryCode == null && this.categoryName == null) {
            return null;
        }
        com.cvdcms.DTO.ServiceCategoryDTO view = new com.cvdcms.DTO.ServiceCategoryDTO();
        ServiceClinicalSpecsVO specs = this.clinicalSpecs;
        Long catId = specs != null ? specs.getCategoryId() : null;
        if (catId == null && this.categoryCode != null) {
            catId = ((long) (this.categoryCode.hashCode() & 0x7fffffff)) + 1L;
        }
        view.setCategoryId(catId);
        view.setCategoryCode(this.categoryCode);
        view.setCategoryName(this.categoryName);
        view.setCategoryType(specs != null && specs.getCategoryType() != null
                ? specs.getCategoryType()
                : (this.serviceType != null ? this.serviceType : ServiceType.PROCEDURE));
        view.setDisplayOrder(specs != null && specs.getCategoryDisplayOrder() != null
                ? specs.getCategoryDisplayOrder()
                : 0);
        view.setIsActive(specs == null || specs.getCategoryIsActive() == null
                ? Boolean.TRUE
                : specs.getCategoryIsActive());
        return view;
    }

    public void setCategory(com.cvdcms.DTO.ServiceCategoryDTO category) {
        if (category == null) {
            this.categoryCode = "GENERAL";
            this.categoryName = "Dịch vụ chung";
            return;
        }
        this.categoryCode = category.getCategoryCode() != null ? category.getCategoryCode() : "GENERAL";
        this.categoryName = category.getCategoryName() != null ? category.getCategoryName() : "Dịch vụ chung";
        ServiceClinicalSpecsVO specs = getOrCreateClinicalSpecs();
        specs.setCategoryId(category.getCategoryId());
        specs.setCategoryType(category.getCategoryType());
        specs.setCategoryDisplayOrder(category.getDisplayOrder() != null ? category.getDisplayOrder() : 0);
        specs.setCategoryIsActive(category.getIsActive() != null ? category.getIsActive() : Boolean.TRUE);
    }

    @Transient
    public BigDecimal getSurchargeAmount() {
        return this.commercialPolicy != null && this.commercialPolicy.getSurchargeAmount() != null
                ? this.commercialPolicy.getSurchargeAmount()
                : BigDecimal.ZERO;
    }

    public void setSurchargeAmount(BigDecimal surchargeAmount) {
        getOrCreateCommercialPolicy().setSurchargeAmount(
                surchargeAmount != null ? surchargeAmount : BigDecimal.ZERO
        );
    }

    @Transient
    public List<ServiceCommercialPolicyVO.ComboItemVO> getComboItems() {
        return this.commercialPolicy != null && this.commercialPolicy.getComboItems() != null
                ? this.commercialPolicy.getComboItems()
                : List.of();
    }

    @Transient
    public List<ServiceCommercialPolicyVO.CommissionPolicyVO> getCommissionPolicies() {
        return this.commercialPolicy != null && this.commercialPolicy.getCommissionPolicies() != null
                ? this.commercialPolicy.getCommissionPolicies()
                : List.of();
    }

    @Transient
    public List<ServiceSchedulingConfigVO.ResourceRequirementVO> getResourceRequirements() {
        return this.schedulingConfig != null && this.schedulingConfig.getResourceRequirements() != null
                ? this.schedulingConfig.getResourceRequirements()
                : List.of();
    }

    @Transient
    public String getResultTemplateJson() {
        return this.clinicalSpecs != null ? this.clinicalSpecs.getResultTemplateJson() : null;
    }

    public void setResultTemplateJson(String resultTemplateJson) {
        getOrCreateClinicalSpecs().setResultTemplateJson(resultTemplateJson);
    }

    @Transient
    public String getTechnicalRequirements() {
        return this.clinicalSpecs != null ? this.clinicalSpecs.getTechnicalRequirements() : null;
    }

    public void setTechnicalRequirements(String technicalRequirements) {
        getOrCreateClinicalSpecs().setTechnicalRequirements(technicalRequirements);
    }

    @Transient
    public String getDescription() {
        return this.clinicalSpecs != null ? this.clinicalSpecs.getDescription() : null;
    }

    public void setDescription(String description) {
        getOrCreateClinicalSpecs().setDescription(description);
    }

    @Transient
    public String getImageUrl() {
        return this.clinicalSpecs != null ? this.clinicalSpecs.getImageUrl() : null;
    }

    public void setImageUrl(String imageUrl) {
        getOrCreateClinicalSpecs().setImageUrl(imageUrl);
    }

    @Transient
    public Integer getWarrantyMonths() {
        return this.schedulingConfig != null ? this.schedulingConfig.getWarrantyMonths() : null;
    }

    public void setWarrantyMonths(Integer warrantyMonths) {
        getOrCreateSchedulingConfig().setWarrantyMonths(warrantyMonths);
    }

    @Transient
    public Integer getEstimatedDurationMinutes() {
        return this.schedulingConfig != null && this.schedulingConfig.getEstimatedDurationMinutes() != null
                ? this.schedulingConfig.getEstimatedDurationMinutes()
                : 30;
    }

    public void setEstimatedDurationMinutes(Integer estimatedDurationMinutes) {
        getOrCreateSchedulingConfig().setEstimatedDurationMinutes(
                estimatedDurationMinutes != null ? estimatedDurationMinutes : 30
        );
    }

    @Transient
    public Integer getPreparationDurationMinutes() {
        return this.schedulingConfig != null && this.schedulingConfig.getPreparationDurationMinutes() != null
                ? this.schedulingConfig.getPreparationDurationMinutes()
                : 0;
    }

    public void setPreparationDurationMinutes(Integer preparationDurationMinutes) {
        getOrCreateSchedulingConfig().setPreparationDurationMinutes(
                preparationDurationMinutes != null ? preparationDurationMinutes : 0
        );
    }

    @Transient
    public Integer getProcedureDurationMinutes() {
        return this.schedulingConfig != null && this.schedulingConfig.getProcedureDurationMinutes() != null
                ? this.schedulingConfig.getProcedureDurationMinutes()
                : 30;
    }

    public void setProcedureDurationMinutes(Integer procedureDurationMinutes) {
        getOrCreateSchedulingConfig().setProcedureDurationMinutes(
                procedureDurationMinutes != null ? procedureDurationMinutes : 30
        );
    }

    @Transient
    public Integer getTurnoverDurationMinutes() {
        return this.schedulingConfig != null && this.schedulingConfig.getTurnoverDurationMinutes() != null
                ? this.schedulingConfig.getTurnoverDurationMinutes()
                : 0;
    }

    public void setTurnoverDurationMinutes(Integer turnoverDurationMinutes) {
        getOrCreateSchedulingConfig().setTurnoverDurationMinutes(
                turnoverDurationMinutes != null ? turnoverDurationMinutes : 0
        );
    }

    @Transient
    public Boolean getRequiresChair() {
        return this.schedulingConfig == null || this.schedulingConfig.getRequiresChair() == null
                ? Boolean.TRUE
                : this.schedulingConfig.getRequiresChair();
    }

    public void setRequiresChair(Boolean requiresChair) {
        getOrCreateSchedulingConfig().setRequiresChair(requiresChair != null ? requiresChair : Boolean.TRUE);
    }

    @Transient
    public Boolean getIsRoomExclusive() {
        return this.schedulingConfig != null && Boolean.TRUE.equals(this.schedulingConfig.getIsRoomExclusive());
    }

    public void setIsRoomExclusive(Boolean isRoomExclusive) {
        getOrCreateSchedulingConfig().setIsRoomExclusive(Boolean.TRUE.equals(isRoomExclusive));
    }

    @Transient
    public Boolean getDoctorRequiredInPrep() {
        return this.schedulingConfig != null && Boolean.TRUE.equals(this.schedulingConfig.getDoctorRequiredInPrep());
    }

    public void setDoctorRequiredInPrep(Boolean doctorRequiredInPrep) {
        getOrCreateSchedulingConfig().setDoctorRequiredInPrep(Boolean.TRUE.equals(doctorRequiredInPrep));
    }

    @Transient
    public Boolean getDoctorRequiredInTurnover() {
        return this.schedulingConfig != null && Boolean.TRUE.equals(this.schedulingConfig.getDoctorRequiredInTurnover());
    }

    public void setDoctorRequiredInTurnover(Boolean doctorRequiredInTurnover) {
        getOrCreateSchedulingConfig().setDoctorRequiredInTurnover(Boolean.TRUE.equals(doctorRequiredInTurnover));
    }

    @Transient
    public Boolean getIsDefaultConsultation() {
        return this.schedulingConfig != null && Boolean.TRUE.equals(this.schedulingConfig.getIsDefaultConsultation());
    }

    public void setIsDefaultConsultation(Boolean isDefaultConsultation) {
        getOrCreateSchedulingConfig().setIsDefaultConsultation(Boolean.TRUE.equals(isDefaultConsultation));
    }

    @Transient
    public Boolean getAllowSameVisit() {
        return this.schedulingConfig == null || this.schedulingConfig.getAllowSameVisit() == null
                ? Boolean.TRUE
                : this.schedulingConfig.getAllowSameVisit();
    }

    public void setAllowSameVisit(Boolean allowSameVisit) {
        getOrCreateSchedulingConfig().setAllowSameVisit(allowSameVisit == null || allowSameVisit);
    }

    /** Kiểm tra dịch vụ có quy trình đang kích hoạt kèm bước Cận lâm sàng / Labo bắt buộc (không cho bỏ qua bằng nút Làm nhanh). */
    @Transient
    @JsonIgnore
    public boolean requiresStepByStepWorkflow() {
        if (this.workflowDefinition == null
                || this.workflowDefinition.getStatus() != WorkflowTemplateStatus.ACTIVE) {
            return false;
        }
        var ver = this.workflowDefinition.getActiveOrLatestVersion();
        if (ver == null || ver.getSteps().isEmpty()) {
            return false;
        }
        return ver.getSteps().stream().anyMatch(st -> {
            if (st == null || Boolean.TRUE.equals(st.getIsOptional()) || st.getStatus() == StepStatus.INACTIVE) {
                return false;
            }
            if (st.getStepType() == StepType.PARACLINICAL
                    || "PROSTHETICS_LABO".equalsIgnoreCase(st.getFrameKey())
                    || "XRAY".equalsIgnoreCase(st.getFrameKey())) {
                return true;
            }
            String name = st.getStepName() != null ? st.getStepName().toLowerCase() : "";
            return name.contains("labo") || name.contains("mão")
                    || name.contains("thử sườn") || name.contains("lấy dấu");
        });
    }

    @Transient
    public LocalDateTime getCreatedAt() {
        return this.updatedAt;
    }

    @Transient
    public String getSanitizedDescription() {
        String desc = getDescription();
        if (desc == null || desc.isBlank()) {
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

        String cleaned = Jsoup.clean(desc, "https://cvdcms.local", safelist);
        Document doc = Jsoup.parseBodyFragment(cleaned);
        for (Element el : doc.select("[style]")) {
            String style = el.attr("style");
            if (style != null && style.toLowerCase().matches(".*(expression\\s*\\(|javascript\\s*:|vbscript\\s*:|-moz-binding).*")) {
                el.removeAttr("style");
            }
        }
        for (Element el : doc.select("[href], [src]")) {
            for (String attr : new String[]{"href", "src"}) {
                if (el.hasAttr(attr)) {
                    String val = el.attr(attr).trim().toLowerCase();
                    if (val.startsWith("javascript:") || val.startsWith("vbscript:") || val.startsWith("data:text/html")) {
                        el.removeAttr(attr);
                    }
                }
            }
        }
        if (doc.text().replace("\u00A0", "").isBlank() && doc.select("img").isEmpty()) {
            return null;
        }
        return doc.body().html();
    }
}
