package com.xdp.erp.accounting.new_feature.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.new_feature.constant.ApplicationConstant.ValidationCode;
import com.xdp.erp.accounting.new_feature.dto.*;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastDetail;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastHeader;
import com.xdp.erp.accounting.new_feature.model.ForecastingIndicator;
import com.xdp.erp.accounting.new_feature.repo.CashflowForecastDetailRepo;
import com.xdp.erp.accounting.new_feature.repo.CashflowForecastHeaderRepo;
import com.xdp.erp.accounting.new_feature.repo.ForecastingIndicatorRepo;
import com.xdp.erp.accounting.new_feature.utils.CashflowCommonUtils;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.erp.CashflowTypeDTO;
import com.xdp.md.sdk.enums.ForecastingMethod;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ForecastingIndicatorService {

    private final ForecastingIndicatorRepo indicatorRepo;
    private final CashflowForecastHeaderRepo headerRepo;
    private final CashflowForecastDetailRepo detailRepo;
    private final ErpMdModuleService erpMdModuleService;
    private final ObjectMapper objectMapper;

    private static final Pattern CODE_PATTERN = Pattern.compile("\\[([^\\[\\]]+)\\]");
    private final ExpressionParser spelParser = new SpelExpressionParser();

    public List<ForecastingIndicatorDTO> getByHeaderId(Long cid, Long headerId) {
        CashflowForecastHeader header = headerRepo.findByIdAndCompanyIdAndStatus(headerId, cid, 1)
                .orElseThrow(() -> new BusinessException(ValidationCode.cashflow_forecast_not_found));

        List<ForecastingIndicator> indicators = indicatorRepo.findByForecastHeaderIdOrderBySortAsc(headerId);
        return indicators.stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }


    @Transactional
    public List<ForecastingIndicatorDTO> bulkUpdate(Long cid, String uid, Long headerId, ForecastingIndicatorDTO.BulkUpdateReq req) {
        CashflowForecastHeader header = headerRepo.findByIdAndCompanyIdAndStatus(headerId, cid, 1)
                .orElseThrow(() -> new BusinessException(ValidationCode.cashflow_forecast_not_found));

        List<ForecastingIndicatorDTO> dtos = req.getIndicators() != null ? req.getIndicators() : Collections.emptyList();

        // 1. Kiểm tra tính hợp lệ toàn diện của bộ chỉ tiêu
        validateIndicators(cid, uid, dtos);

        List<ForecastingIndicator> currentList = indicatorRepo.findByForecastHeaderIdOrderBySortAsc(headerId);
        Map<Long, ForecastingIndicator> currentMap = currentList.stream()
                .filter(i -> i.getId() != null)
                .collect(Collectors.toMap(ForecastingIndicator::getId, i -> i));

        Set<Long> updatedIds = new HashSet<>();
        List<ForecastingIndicator> toSave = new ArrayList<>();

        for (ForecastingIndicatorDTO dto : dtos) {
            ForecastingIndicator entity;
            if (dto.getId() != null && currentMap.containsKey(dto.getId())) {
                entity = currentMap.get(dto.getId());
                updatedIds.add(dto.getId());
            } else {
                entity = ForecastingIndicator.builder()
                        .companyId(cid)
                        .forecastHeaderId(headerId)
                        .forecastPeriod(header.getForecastPeriod())
                        .periodType(header.getPeriodType())
                        .startDate(header.getStartDate())
                        .endDate(header.getEndDate())
                        .isCustom(true)
                        .status(1)
                        .createBy(uid)
                        .createDate(Instant.now())
                        .build();
            }

            // Cập nhật các trường cấu hình
            if (StringUtils.hasText(dto.getCode())) entity.setCode(dto.getCode());
            if (StringUtils.hasText(dto.getName())) entity.setName(dto.getName());
            entity.setDescription(dto.getDescription());
            entity.setCashflowTypeId(dto.getCashflowTypeId());
            entity.setCashflowTypeCode(dto.getCashflowTypeCode());
            entity.setCashflowTypeName(dto.getCashflowTypeName());
            entity.setCashflowTypeGroup(dto.getCashflowTypeGroup());
            entity.setCashflowTypeGroupName(dto.getCashflowTypeGroupName());
            entity.setAccountCode(dto.getAccountCode());
            entity.setNature(dto.getNature());
            entity.setNatureName(dto.getNatureName());
            entity.setType(dto.getType());
            entity.setOperation(dto.getOperation());
            entity.setForecastingMethod(dto.getForecastingMethod());
            entity.setSort(dto.getSort() != null ? dto.getSort() : 999);
            entity.setIsBold(dto.getIsBold() != null ? dto.getIsBold() : 0);
            entity.setLevel(dto.getLevel());
            entity.setParentId(dto.getParentId());
            entity.setParentCode(dto.getParentCode());
            entity.setIsLeaf(dto.getIsLeaf());
            entity.setUnit(dto.getUnit());
            entity.setPaymentMethodType(dto.getPaymentMethodType());
            entity.setTargetValue(dto.getTargetValue());
            entity.setOpeningBalanceTarget(dto.getOpeningBalanceTarget());
            entity.setClosingBalanceTarget(dto.getClosingBalanceTarget());
            entity.setInflowTarget(dto.getInflowTarget());
            entity.setOutflowTarget(dto.getOutflowTarget());
            entity.setAppliedPeriods(dto.getAppliedPeriods());
            entity.setApplyAllPeriods(dto.getApplyAllPeriods());
            entity.setStatus(dto.getStatus() != null ? dto.getStatus() : 1);
            if (dto.getForecastAmount() != null) {
                entity.setForecastAmount(dto.getForecastAmount());
                entity.setCurrentValue(dto.getForecastAmount());
            }
            entity.setUpdateBy(uid);
            entity.setModifiedDate(Instant.now());

            toSave.add(entity);
        }

        // Xử lý các bản ghi bị xóa nếu deleteRemoved = true
        if (Boolean.TRUE.equals(req.getDeleteRemoved())) {
            for (ForecastingIndicator current : currentList) {
                if (!updatedIds.contains(current.getId())) {
                    current.setStatus(0);
                    current.setUpdateBy(uid);
                    current.setModifiedDate(Instant.now());
                    toSave.add(current);
                }
            }
        }

        indicatorRepo.saveAll(toSave);

        // Đồng bộ các bản ghi CashflowForecastDetail nếu đã tồn tại cho kỳ này
        List<CashflowForecastDetail> existingDetails = detailRepo.findByForecastHeaderIdOrderBySortAsc(headerId);
        if (!CollectionUtils.isEmpty(existingDetails)) {
            Map<String, ForecastingIndicator> codeToIndicator = toSave.stream()
                    .filter(i -> StringUtils.hasText(i.getCode()))
                    .collect(Collectors.toMap(ForecastingIndicator::getCode, i -> i, (a, b) -> a));

            for (CashflowForecastDetail detail : existingDetails) {
                ForecastingIndicator matched = null;
                if (detail.getCashflowTypeCode() != null && codeToIndicator.containsKey(detail.getCashflowTypeCode())) {
                    matched = codeToIndicator.get(detail.getCashflowTypeCode());
                }
                if (matched != null) {
                    detail.setSort(matched.getSort());
                    detail.setStatus(matched.getStatus());
                    detail.setCashflowTypeName(matched.getName());
                    detail.setNature(matched.getNature());
                    detail.setNatureName(matched.getNatureName());
                    detail.setCashflowTypeGroup(matched.getCashflowTypeGroup());
                    detail.setCashflowTypeGroupName(matched.getCashflowTypeGroupName());
                    detail.setType(matched.getType());
                    detail.setOperation(matched.getOperation());
                    detail.setForecastingMethod(matched.getForecastingMethod());
                    detail.setIsBold(matched.getIsBold());
                    detail.setDescription(matched.getDescription());
                    if (matched.getForecastAmount() != null) {
                        detail.setForecastAmount(matched.getForecastAmount());
                    }
                    detail.setUpdateBy(uid);
                    detail.setModifiedDate(Instant.now());
                } else if (Boolean.TRUE.equals(req.getDeleteRemoved())) {
                    detail.setStatus(0);
                    detail.setUpdateBy(uid);
                    detail.setModifiedDate(Instant.now());
                }
            }
            detailRepo.saveAll(existingDetails);
        }

        return getByHeaderId(cid, headerId);
    }

    @Transactional
    public List<ForecastingIndicatorDTO> copy(Long cid, String uid, ForecastingIndicatorDTO.CopyReq req) {
        if (req.getSourceHeaderId() == null || req.getTargetHeaderId() == null) {
            throw new BusinessException(ValidationCode.cashflow_forecast_not_found);
        }

        // 1. Tìm kỳ nguồn
        CashflowForecastHeader sourceHeader = headerRepo.findByIdAndCompanyIdAndStatus(req.getSourceHeaderId(), cid, 1)
                .orElseThrow(() -> new BusinessException(ValidationCode.cashflow_forecast_not_found));

        // 2. Tìm kỳ đích
        CashflowForecastHeader targetHeader = headerRepo.findByIdAndCompanyIdAndStatus(req.getTargetHeaderId(), cid, 1)
                .orElseThrow(() -> new BusinessException(ValidationCode.cashflow_forecast_not_found));


        // 3. Lấy danh sách chỉ tiêu nguồn
        List<ForecastingIndicator> sourceIndicators = indicatorRepo
                .findByForecastHeaderIdOrderBySortAsc(sourceHeader.getId());
        if (CollectionUtils.isEmpty(sourceIndicators)) {
            throw new BusinessException(ValidationCode.cashflow_forecast_source_period_empty);
        }

        // 4. Kiểm tra danh sách chỉ tiêu đích
        List<ForecastingIndicator> targetIndicators = indicatorRepo
                .findByForecastHeaderIdOrderBySortAsc(targetHeader.getId());
        if (!CollectionUtils.isEmpty(targetIndicators)) {
            if (!Boolean.TRUE.equals(req.getIsOverride())) {
                throw new BusinessException(ValidationCode.cashflow_forecast_target_period_already_configured);
            }
            // Nếu ghi đè: xóa các chỉ tiêu cũ của kỳ đích
            indicatorRepo.deleteByForecastHeaderId(targetHeader.getId());
        }

        // 5. Clone toàn bộ chỉ tiêu sang kỳ đích (chỉ copy cấu hình, reset các trường số liệu thực tế)
        List<ForecastingIndicator> copiedIndicators = new ArrayList<>();
        for (ForecastingIndicator src : sourceIndicators) {
            ForecastingIndicator clone = ForecastingIndicator.builder()
                    .companyId(cid)
                    .forecastHeaderId(targetHeader.getId())
                    .forecastPeriod(targetHeader.getForecastPeriod())
                    .periodType(targetHeader.getPeriodType())
                    .startDate(targetHeader.getStartDate())
                    .endDate(targetHeader.getEndDate())
                    .code(src.getCode())
                    .name(src.getName())
                    .description(src.getDescription())
                    .cashflowTypeId(src.getCashflowTypeId())
                    .cashflowTypeCode(src.getCashflowTypeCode())
                    .cashflowTypeName(src.getCashflowTypeName())
                    .cashflowTypeGroup(src.getCashflowTypeGroup())
                    .cashflowTypeGroupName(src.getCashflowTypeGroupName())
                    .accountCode(src.getAccountCode())
                    .nature(src.getNature())
                    .natureName(src.getNatureName())
                    .type(src.getType())
                    .operation(src.getOperation())
                    .forecastingMethod(src.getForecastingMethod())
                    .sort(src.getSort())
                    .isBold(src.getIsBold())
                    .level(src.getLevel())
                    .parentId(src.getParentId())
                    .parentCode(src.getParentCode())
                    .isLeaf(src.getIsLeaf())
                    .unit(src.getUnit())
                    .paymentMethodType(src.getPaymentMethodType())
                    .targetValue(src.getTargetValue())
                    .openingBalanceTarget(src.getOpeningBalanceTarget())
                    .closingBalanceTarget(src.getClosingBalanceTarget())
                    .inflowTarget(src.getInflowTarget())
                    .outflowTarget(src.getOutflowTarget())
                    .currentValue(BigDecimal.ZERO) // Reset actual data
                    .forecastAmount(BigDecimal.ZERO) // Reset actual data
                    .source("[]") // Reset breakdown JSON
                    .appliedPeriods(src.getAppliedPeriods())
                    .applyAllPeriods(src.getApplyAllPeriods())
                    .isCustom(src.getIsCustom())
                    .status(src.getStatus() != null ? src.getStatus() : 1)
                    .createBy(uid)
                    .updateBy(uid)
                    .createDate(Instant.now())
                    .modifiedDate(Instant.now())
                    .build();

            copiedIndicators.add(clone);
        }

        indicatorRepo.saveAll(copiedIndicators);
        return getByHeaderId(cid, targetHeader.getId());
    }

    @Transactional
    public List<ForecastingIndicatorDTO> resetToDefault(Long cid, String uid, Long headerId) {
        CashflowForecastHeader header = headerRepo.findByIdAndCompanyIdAndStatus(headerId, cid, 1)
                .orElseThrow(() -> new BusinessException(ValidationCode.cashflow_forecast_not_found));

        // 1. Xóa các chỉ tiêu hiện tại của kỳ
        indicatorRepo.deleteByForecastHeaderId(headerId);

        // 2. Lấy toàn bộ danh mục Loại dòng tiền (CashflowType) từ md-service
        List<CashflowTypeDTO> allCashflowTypes = erpMdModuleService.getAllCashflowTypes(cid, uid);
        if (CollectionUtils.isEmpty(allCashflowTypes)) {
            throw new BusinessException(ValidationCode.cashflow_forecast_detail_type_not_found);
        }

        List<CashflowTypeDTO> sortedCashflowTypes = new ArrayList<>(allCashflowTypes);
        sortedCashflowTypes.sort(Comparator.comparing(c -> c.getSort() != null ? c.getSort() : 999));

        List<ForecastingIndicator> defaultIndicators = new ArrayList<>();
        for (CashflowTypeDTO cfType : sortedCashflowTypes) {
            ForecastingIndicator indicator = ForecastingIndicator.builder()
                    .companyId(cid)
                    .forecastHeaderId(headerId)
                    .forecastPeriod(header.getForecastPeriod())
                    .periodType(header.getPeriodType())
                    .startDate(header.getStartDate())
                    .endDate(header.getEndDate())
                    .code(cfType.getCashflowTypeCode())
                    .name(cfType.getCashflowTypeName())
                    .description(cfType.getDescription())
                    .cashflowTypeId(cfType.getId())
                    .cashflowTypeCode(cfType.getCashflowTypeCode())
                    .cashflowTypeName(cfType.getCashflowTypeName())
                    .cashflowTypeGroup(cfType.getCashflowTypeGroup())
                    .cashflowTypeGroupName(cfType.getCashflowTypeGroupName())
                    .nature(cfType.getNature())
                    .natureName(cfType.getNatureName())
                    .type(cfType.getType())
                    .operation(cfType.getOperation())
                    .forecastingMethod(cfType.getForecastingMethod())
                    .sort(cfType.getSort() != null ? cfType.getSort() : 999)
                    .isBold(cfType.getIsBold() != null ? cfType.getIsBold() : 0)
                    .currentValue(BigDecimal.ZERO)
                    .forecastAmount(BigDecimal.ZERO)
                    .source("[]")
                    .isCustom(false)
                    .status(1)
                    .createBy(uid)
                    .updateBy(uid)
                    .createDate(Instant.now())
                    .modifiedDate(Instant.now())
                    .build();

            defaultIndicators.add(indicator);
        }

        indicatorRepo.saveAll(defaultIndicators);
        return getByHeaderId(cid, headerId);
    }

    private String toSpelExpression(String operation, java.util.function.Consumer<String> onCode) {
        Matcher matcher = CODE_PATTERN.matcher(operation);
        StringBuilder sb = new StringBuilder();
        int varIndex = 0;
        while (matcher.find()) {
            String code = matcher.group(1).trim();
            if (onCode != null) {
                onCode.accept(code);
            }
            matcher.appendReplacement(sb, Matcher.quoteReplacement("#v" + (varIndex++)));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    public ForecastingIndicatorDTO.ValidateFormulaRes validateFormula(ForecastingIndicatorDTO.ValidateFormulaReq req) {
        if (req == null || !StringUtils.hasText(req.getOperation())) {
            return ForecastingIndicatorDTO.ValidateFormulaRes.builder()
                    .isValid(true)
                    .spelExpression("")
                    .referencedCodes(Collections.emptyList())
                    .missingCodes(Collections.emptyList())
                    .build();
        }

        String operation = req.getOperation().trim();
        List<String> availableCodes = req.getAvailableCodes() != null ? req.getAvailableCodes() : Collections.emptyList();
        Set<String> availableCodeSet = new HashSet<>(availableCodes);

        List<String> referencedCodes = new ArrayList<>();
        List<String> missingCodes = new ArrayList<>();

        String spelExpression = toSpelExpression(operation, code -> {
            referencedCodes.add(code);
            if (!availableCodeSet.isEmpty() && !availableCodeSet.contains(code)) {
                missingCodes.add(code);
            }
        });

        try {
            // Kiểm tra cú pháp SpEL
            spelParser.parseExpression(spelExpression);

            boolean hasMissing = !missingCodes.isEmpty();
            return ForecastingIndicatorDTO.ValidateFormulaRes.builder()
                    .isValid(!hasMissing)
                    .spelExpression(spelExpression)
                    .referencedCodes(referencedCodes)
                    .missingCodes(missingCodes)
                    .errorMessage(hasMissing ? "Các mã chỉ tiêu sau không tồn tại trong kỳ: " + String.join(", ", missingCodes) : null)
                    .build();
        } catch (Exception ex) {
            return ForecastingIndicatorDTO.ValidateFormulaRes.builder()
                    .isValid(false)
                    .spelExpression(spelExpression)
                    .referencedCodes(referencedCodes)
                    .missingCodes(missingCodes)
                    .errorMessage("Lỗi cú pháp công thức: " + ex.getMessage())
                    .build();
        }
    }

    private ForecastingIndicatorDTO toDTO(ForecastingIndicator entity) {
        return ForecastingIndicatorDTO.builder()
                .id(entity.getId())
                .companyId(entity.getCompanyId())
                .forecastHeaderId(entity.getForecastHeaderId())
                .code(entity.getCode())
                .name(entity.getName())
                .description(entity.getDescription())
                .cashflowTypeId(entity.getCashflowTypeId())
                .cashflowTypeCode(entity.getCashflowTypeCode())
                .cashflowTypeName(entity.getCashflowTypeName())
                .cashflowTypeGroup(entity.getCashflowTypeGroup())
                .cashflowTypeGroupName(entity.getCashflowTypeGroupName())
                .accountCode(entity.getAccountCode())
                .nature(entity.getNature())
                .natureName(entity.getNatureName())
                .type(entity.getType())
                .operation(entity.getOperation())
                .forecastingMethod(entity.getForecastingMethod())
                .sort(entity.getSort())
                .isBold(entity.getIsBold())
                .level(entity.getLevel())
                .parentId(entity.getParentId())
                .parentCode(entity.getParentCode())
                .isLeaf(entity.getIsLeaf())
                .unit(entity.getUnit())
                .paymentMethodType(entity.getPaymentMethodType())
                .targetValue(entity.getTargetValue())
                .openingBalanceTarget(entity.getOpeningBalanceTarget())
                .closingBalanceTarget(entity.getClosingBalanceTarget())
                .inflowTarget(entity.getInflowTarget())
                .outflowTarget(entity.getOutflowTarget())
                .currentValue(entity.getCurrentValue())
                .forecastAmount(entity.getForecastAmount())
                .forecastPeriod(entity.getForecastPeriod())
                .periodType(entity.getPeriodType())
                .startDate(entity.getStartDate())
                .endDate(entity.getEndDate())
                .appliedPeriods(entity.getAppliedPeriods())
                .applyAllPeriods(entity.getApplyAllPeriods())
                .source(entity.getSource())
                .items(parseItemsJson(entity.getSource()))
                .isCustom(entity.getIsCustom())
                .status(entity.getStatus())
                .createBy(entity.getCreateBy())
                .createDate(entity.getCreateDate())
                .updateBy(entity.getUpdateBy())
                .modifiedDate(entity.getModifiedDate())
                .build();
    }

    private List<CashflowForecastItemDTO> parseItemsJson(String sourceJson) {
        return CashflowCommonUtils.parseItemsJson(objectMapper, sourceJson);
    }

    public void validateIndicators(Long cid, String uid, List<ForecastingIndicatorDTO> dtos) {
        if (CollectionUtils.isEmpty(dtos)) {
            return;
        }

        Set<String> seenCodes = new HashSet<>();
        Set<Long> seenCashflowTypeIds = new HashSet<>();
        Map<String, List<String>> graph = new HashMap<>();

        for (ForecastingIndicatorDTO dto : dtos) {
            // 1. Kiểm tra bắt buộc phải có mã và tên chỉ tiêu
            if (!StringUtils.hasText(dto.getCode())) {
                throw new BusinessException(ValidationCode.cashflow_forecast_indicator_code_required);
            }
            if (!StringUtils.hasText(dto.getName())) {
                throw new BusinessException(ValidationCode.cashflow_forecast_indicator_name_required);
            }

            String codeUpper = dto.getCode().trim().toUpperCase();
            // 2. Kiểm tra trùng lặp mã chỉ tiêu
            if (!seenCodes.add(codeUpper)) {
                throw new BusinessException(ValidationCode.cashflow_forecast_duplicate_indicator_code);
            }

            // 3. Kiểm tra tính hợp lệ của Loại chỉ tiêu (SUMMARY vs DETAIL)
            if ("SUMMARY".equalsIgnoreCase(dto.getType())) {
                if (!StringUtils.hasText(dto.getOperation())) {
                    throw new BusinessException(ValidationCode.cashflow_forecast_summary_require_operation);
                }
            } else if ("DETAIL".equalsIgnoreCase(dto.getType())) {
                if (dto.getCashflowTypeId() != null) {
                    // Kiểm tra không được gán trùng Loại dòng tiền giữa nhiều chỉ tiêu DETAIL
                    if (!seenCashflowTypeIds.add(dto.getCashflowTypeId())) {
                        throw new BusinessException(ValidationCode.cashflow_forecast_duplicate_cashflow_type);
                    }
                }
            }

            // 4. Kiểm tra tương thích giữa Tính chất dòng tiền (nature) và Phương pháp dự báo (forecastingMethod)
            if (StringUtils.hasText(dto.getNature()) && dto.getForecastingMethod() != null) {
                String nature = dto.getNature().trim();
                if ("inflow".equalsIgnoreCase(nature) && dto.getForecastingMethod() == ForecastingMethod.AP_DIRECT_DUE_DATE) {
                    throw new BusinessException(ValidationCode.cashflow_forecast_nature_method_mismatch);
                }
                if ("outflow".equalsIgnoreCase(nature) && dto.getForecastingMethod() == ForecastingMethod.AR_DIRECT_DUE_DATE) {
                    throw new BusinessException(ValidationCode.cashflow_forecast_nature_method_mismatch);
                }
            }

            // 5. Kiểm tra cú pháp SpEL và thu thập tham chiếu công thức
            if (StringUtils.hasText(dto.getOperation())) {
                List<String> refs = new ArrayList<>();
                String spelExpr = toSpelExpression(dto.getOperation(), code -> refs.add(code.toUpperCase()));
                graph.put(codeUpper, refs);

                try {
                    spelParser.parseExpression(spelExpr);
                } catch (Exception ex) {
                    throw new BusinessException(ValidationCode.cashflow_forecast_invalid_formula);
                }
            }
        }

        // 6. Kiểm tra tham chiếu vòng lặp (Circular Dependency)
        checkCircularDependencies(graph);
    }

    private void checkCircularDependencies(Map<String, List<String>> graph) {
        Set<String> visited = new HashSet<>();
        Set<String> recStack = new HashSet<>();

        for (String node : graph.keySet()) {
            if (!visited.contains(node)) {
                if (hasCycle(node, graph, visited, recStack)) {
                    throw new BusinessException(ValidationCode.cashflow_forecast_circular_dependency);
                }
            }
        }
    }

    private boolean hasCycle(String current, Map<String, List<String>> graph, Set<String> visited, Set<String> recStack) {
        visited.add(current);
        recStack.add(current);

        List<String> neighbors = graph.getOrDefault(current, Collections.emptyList());
        for (String neighbor : neighbors) {
            if (recStack.contains(neighbor)) {
                return true;
            }
            if (!visited.contains(neighbor)) {
                if (hasCycle(neighbor, graph, visited, recStack)) {
                    return true;
                }
            }
        }

        recStack.remove(current);
        return false;
    }
}
