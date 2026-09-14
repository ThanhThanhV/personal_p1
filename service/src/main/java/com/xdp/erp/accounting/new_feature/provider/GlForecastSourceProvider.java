package com.xdp.erp.accounting.new_feature.provider;

import com.xdp.erp.accounting.model.GlTransDetails;
import com.xdp.erp.accounting.model.GlTransHeader;
import com.xdp.erp.accounting.new_feature.dto.AvailableForecastDocumentDTO;
import com.xdp.erp.accounting.repo.GlTransDetailsRepo;
import com.xdp.erp.accounting.repo.GlTransHeaderRepo;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.md.sdk.dto.erp.CashflowTypeDTO;
import com.xdp.md.sdk.dto.erp.TransactionTypeDTO;
import com.xdp.md.sdk.enums.ForecastingMethod;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
public class GlForecastSourceProvider implements ForecastDocumentSourceProvider {

    private final GlTransHeaderRepo glTransHeaderRepo;
    private final GlTransDetailsRepo glTransDetailsRepo;
    private final ErpMdModuleService erpMdModuleService;

    @Override
    public String getSource() {
        return "GL";
    }

    @Override
    public boolean supportsNature(String nature) {
        return true;
    }

    @Override
    public List<AvailableForecastDocumentDTO> fetchDocuments(DocumentSearchCriteria criteria) {
        try {
            Instant queryFromDate = criteria.getFromDate();
            List<GlTransHeader> glHeaders = glTransHeaderRepo.findApprovedGlTransactionsForForecast(
                    criteria.getCompanyId(), queryFromDate, criteria.getToDate()
            );
            if (CollectionUtils.isEmpty(glHeaders)) {
                return Collections.emptyList();
            }

            List<Long> headerIds = glHeaders.stream()
                    .map(GlTransHeader::getId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toList());

            Map<Long, List<GlTransDetails>> detailsByHeaderId = new HashMap<>();
            if (!headerIds.isEmpty()) {
                List<GlTransDetails> allDetails = glTransDetailsRepo.findByCompanyIdAndGlTransHeaderIdInAndStatus(
                        criteria.getCompanyId(), headerIds, 1
                );
                if (!CollectionUtils.isEmpty(allDetails)) {
                    detailsByHeaderId = allDetails.stream()
                            .filter(d -> d.getGlTransHeaderId() != null)
                            .collect(Collectors.groupingBy(GlTransDetails::getGlTransHeaderId));
                }
            }

            Map<Long, TransactionTypeDTO> transTypeMap = new HashMap<>();
            try {
                List<TransactionTypeDTO> allTrans = erpMdModuleService.getTransactionTypeDTOs(criteria.getCompanyId(), criteria.getUid());
                if (!CollectionUtils.isEmpty(allTrans)) {
                    for (TransactionTypeDTO t : allTrans) {
                        if (t.getId() != null) {
                            transTypeMap.put(t.getId(), t);
                        }
                    }
                }
            } catch (Exception ex) {
                log.debug("Get transaction types for GL provider error: {}", ex.getMessage());
            }

            Map<Long, CashflowTypeDTO> cfTypeMap = new HashMap<>();
            try {
                List<CashflowTypeDTO> allCfTypes = erpMdModuleService.getAllCashflowTypes(criteria.getCompanyId(), criteria.getUid());
                if (!CollectionUtils.isEmpty(allCfTypes)) {
                    for (CashflowTypeDTO cf : allCfTypes) {
                        if (cf.getId() != null) {
                            cfTypeMap.put(cf.getId(), cf);
                        }
                    }
                }
            } catch (Exception ex) {
                log.debug("Get cashflow types for GL provider error: {}", ex.getMessage());
            }

            Instant startOfToday = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant();
            List<AvailableForecastDocumentDTO> result = new ArrayList<>();

            for (GlTransHeader gl : glHeaders) {
                String docNo = gl.getDocumentNumber();
                String refId = String.valueOf(gl.getId());

                // 1. Loại trừ chứng từ đã tồn tại trong dự báo
                if (docNo != null && criteria.getExcludedDocNos() != null && criteria.getExcludedDocNos().contains(docNo.trim().toLowerCase())) {
                    continue;
                }
                if (criteria.getExcludedRefIds() != null && criteria.getExcludedRefIds().contains(refId)) {
                    continue;
                }

                // 1b. Chỉ lấy chứng từ đã được phê duyệt (transactionStage = 3) và không bị hủy
                if (gl.getTransactionStage() != null && !Integer.valueOf(3).equals(gl.getTransactionStage())) {
                    continue;
                }
                if (gl.getCancelStatus() != null && !Integer.valueOf(0).equals(gl.getCancelStatus())) {
                    continue;
                }

                // 2. Bỏ qua các bút toán GL sinh ra tự động từ AR hoặc AP để tránh trùng lặp với nguồn AR/AP
                if (gl.getModuleId() != null && (Long.valueOf(2L).equals(gl.getModuleId()) || Long.valueOf(5L).equals(gl.getModuleId()))) {
                    continue;
                }

                List<GlTransDetails> details = detailsByHeaderId.getOrDefault(gl.getId(), Collections.emptyList());

                // 3. Lọc theo CashflowTypeId hoặc Loại giao dịch
                boolean matchesCashflowType = false;
                BigDecimal matchedDetailAmount = BigDecimal.ZERO;

                if (criteria.getCashflowTypeId() != null) {
                    if (Objects.equals(gl.getCashflowTypeId(), criteria.getCashflowTypeId())) {
                        matchesCashflowType = true;
                    }
                    List<GlTransDetails> matchedDetails = details.stream()
                            .filter(d -> Objects.equals(d.getCashflowTypeId(), criteria.getCashflowTypeId()))
                            .collect(Collectors.toList());
                    if (!matchedDetails.isEmpty()) {
                        matchesCashflowType = true;
                        for (GlTransDetails d : matchedDetails) {
                            BigDecimal lineAmt = d.getLocalAmount() != null ? d.getLocalAmount().abs()
                                    : (d.getTransactionAmount() != null ? d.getTransactionAmount().abs() : BigDecimal.ZERO);
                            matchedDetailAmount = matchedDetailAmount.add(lineAmt);
                        }
                    }
                    if (!matchesCashflowType) {
                        continue;
                    }
                }

                // 4. Lọc theo Tính chất dòng tiền (inflow / outflow) nếu có
                if (StringUtils.hasText(criteria.getNature())) {
                    String targetNat = criteria.getNature().trim().toLowerCase();
                    Long effectiveCfId = gl.getCashflowTypeId();
                    if (effectiveCfId == null) {
                        effectiveCfId = details.stream().map(GlTransDetails::getCashflowTypeId).filter(Objects::nonNull).findFirst().orElse(null);
                    }
                    if (effectiveCfId != null) {
                        CashflowTypeDTO cf = cfTypeMap.get(effectiveCfId);
                        if (cf != null && StringUtils.hasText(cf.getNature())) {
                            if (!targetNat.equalsIgnoreCase(cf.getNature().trim())) {
                                continue;
                            }
                        }
                    }
                }

                // 5. Xác định số tiền
                BigDecimal totalAmount = matchedDetailAmount;
                if (totalAmount.compareTo(BigDecimal.ZERO) <= 0) {
                    // Nếu không lọc chi tiết cụ thể: lấy tổng bên Nợ (recordType = 1), hoặc nếu không có thì lấy bên Có (recordType = 2)
                    for (GlTransDetails d : details) {
                        if (Integer.valueOf(1).equals(d.getRecordType())) {
                            BigDecimal lineAmt = d.getLocalAmount() != null ? d.getLocalAmount().abs()
                                    : (d.getTransactionAmount() != null ? d.getTransactionAmount().abs() : BigDecimal.ZERO);
                            totalAmount = totalAmount.add(lineAmt);
                        }
                    }
                    if (totalAmount.compareTo(BigDecimal.ZERO) <= 0) {
                        for (GlTransDetails d : details) {
                            if (Integer.valueOf(2).equals(d.getRecordType())) {
                                BigDecimal lineAmt = d.getLocalAmount() != null ? d.getLocalAmount().abs()
                                        : (d.getTransactionAmount() != null ? d.getTransactionAmount().abs() : BigDecimal.ZERO);
                                totalAmount = totalAmount.add(lineAmt);
                            }
                        }
                    }
                }
                if (totalAmount.compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }

                // 6. Xác định ngày chứng từ và kiểm tra quá hạn
                Instant forecastDate = gl.getDocDate() != null ? gl.getDocDate()
                        : (gl.getPostingDate() != null ? gl.getPostingDate() : gl.getCreateDate());
                if (forecastDate == null) {
                    continue;
                }

                if (criteria.getFromDate() != null && forecastDate.isBefore(criteria.getFromDate())) {
                    continue;
                }
                if (criteria.getToDate() != null && forecastDate.isAfter(criteria.getToDate())) {
                    continue;
                }

                boolean isOverdue = forecastDate.isBefore(startOfToday);
                if (!criteria.isIncludeOverdue() && isOverdue) {
                    continue;
                }

                // 7. Lọc theo từ khóa keyword nếu có
                if (StringUtils.hasText(criteria.getKeyword())) {
                    String kw = criteria.getKeyword().trim().toLowerCase();
                    boolean match = (docNo != null && docNo.toLowerCase().contains(kw))
                            || (gl.getDescription() != null && gl.getDescription().toLowerCase().contains(kw))
                            || (gl.getNamePartner() != null && gl.getNamePartner().toLowerCase().contains(kw));
                    if (!match) {
                        continue;
                    }
                }

                TransactionTypeDTO trans = gl.getTransactionTypeId() != null ? transTypeMap.get(gl.getTransactionTypeId()) : null;

                String method = criteria.getForecastingMethod() != null ? criteria.getForecastingMethod().name() : null;
                if (method == null) {
                    method = "outflow".equalsIgnoreCase(criteria.getNature())
                            ? ForecastingMethod.AP_DIRECT_DUE_DATE.name()
                            : ForecastingMethod.AR_DIRECT_DUE_DATE.name();
                }

                result.add(AvailableForecastDocumentDTO.builder()
                        .refDocumentId(refId)
                        .documentNo(docNo)
                        .source("GL")
                        .forecastingMethod(method)
                        .transactionTypeId(gl.getTransactionTypeId())
                        .transactionTypeCode(trans != null ? trans.getTransactionTypeCode() : null)
                        .transactionTypeName(trans != null ? trans.getTransactionTypeName() : null)
                        .partnerId(gl.getObjectId())
                        .partnerCode(gl.getObjectCode())
                        .partnerName(gl.getNamePartner())
                        .forecastDate(forecastDate)
                        .amount(totalAmount)
                        .description(gl.getDescription())
                        .overdue(isOverdue)
                        .build());
            }

            return result;
        } catch (Exception ex) {
            log.error("Fetch GL documents error: {}", ex.getMessage(), ex);
            return Collections.emptyList();
        }
    }
}
