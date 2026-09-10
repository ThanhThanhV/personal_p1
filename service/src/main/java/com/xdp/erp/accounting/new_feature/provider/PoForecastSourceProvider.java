package com.xdp.erp.accounting.new_feature.provider;

import com.xdp.erp.accounting.model.ApTransHeader;
import com.xdp.erp.accounting.new_feature.client.ScmPoShareService;
import com.xdp.erp.accounting.new_feature.dto.AvailableForecastDocumentDTO;
import com.xdp.erp.accounting.new_feature.dto.ExternalOrderForecastDto;
import com.xdp.erp.accounting.repo.ApTransHeaderRepo;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.md.sdk.dto.erp.TransactionTypeDTO;
import com.xdp.md.sdk.enums.ForecastingMethod;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

@Component
@RequiredArgsConstructor
@Slf4j
public class PoForecastSourceProvider implements ForecastDocumentSourceProvider {

    private final ScmPoShareService scmPoShareService;
    private final ApTransHeaderRepo apTransHeaderRepo;
    private final ErpMdModuleService erpMdModuleService;

    @Override
    public String getSource() {
        return "PO";
    }

    @Override
    public boolean supportsNature(String nature) {
        return !StringUtils.hasText(nature) || "outflow".equalsIgnoreCase(nature.trim());
    }

    @Override
    public List<AvailableForecastDocumentDTO> fetchDocuments(DocumentSearchCriteria criteria) {
        try {
            Instant queryFromDate = criteria.getFromDate();

            // 1. Thu thập các PO ID đã có hóa đơn AP hoặc đã nằm trong danh sách loại trừ
            Set<String> referencedPoIds = new HashSet<>();
            if (!CollectionUtils.isEmpty(criteria.getExcludedRefIds())) {
                referencedPoIds.addAll(criteria.getExcludedRefIds());
            }

            List<ApTransHeader> apInvoices = apTransHeaderRepo.findApprovedInvoicesForForecast(
                    criteria.getCompanyId(), null, criteria.getToDate()
            );
            if (!CollectionUtils.isEmpty(apInvoices)) {
                for (ApTransHeader inv : apInvoices) {
                    if (StringUtils.hasText(inv.getReferenceDocument())) {
                        referencedPoIds.add(inv.getReferenceDocument().trim());
                    }
                    if (StringUtils.hasText(inv.getPurchaseOrderIds())) {
                        for (String poId : inv.getPurchaseOrderIds().split("[,;\\s]+")) {
                            if (StringUtils.hasText(poId)) {
                                referencedPoIds.add(poId.trim());
                            }
                        }
                    }
                }
            }

            // 2. Gọi SCM lấy đơn mua hàng PO đã duyệt chưa có hóa đơn
            List<ExternalOrderForecastDto> openPos = scmPoShareService.fetchApprovedPurchaseOrders(
                    criteria.getCompanyId(), criteria.getUid(), queryFromDate, criteria.getToDate(), referencedPoIds
            );
            if (CollectionUtils.isEmpty(openPos)) {
                return Collections.emptyList();
            }

            // Chuẩn bị map loại giao dịch để tra cứu mã/tên
            Map<String, TransactionTypeDTO> transTypeByCodeMap = new HashMap<>();
            Map<Long, TransactionTypeDTO> transTypeByIdMap = new HashMap<>();
            List<TransactionTypeDTO> allTrans = erpMdModuleService.getTransactionTypeDTOs(criteria.getCompanyId(), criteria.getUid());
            if (!CollectionUtils.isEmpty(allTrans)) {
                for (TransactionTypeDTO t : allTrans) {
                    if (t.getId() != null) {
                        transTypeByIdMap.put(t.getId(), t);
                        if (StringUtils.hasText(t.getTransactionTypeCode())) {
                            transTypeByCodeMap.put(t.getTransactionTypeCode().trim().toUpperCase(), t);
                        }
                    }
                }
            }

            List<AvailableForecastDocumentDTO> result = new ArrayList<>();
            for (ExternalOrderForecastDto po : openPos) {
                if (po.getAmount() == null || po.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }

                String docNo = po.getOrderCode();
                String refId = po.getOrderId();

                // Loại trừ chứng từ đã có
                if (docNo != null && criteria.getExcludedDocNos() != null && criteria.getExcludedDocNos().contains(docNo.trim().toLowerCase())) {
                    continue;
                }
                if (refId != null && criteria.getExcludedRefIds() != null && criteria.getExcludedRefIds().contains(refId.trim())) {
                    continue;
                }

                // Lọc theo Loại giao dịch nếu có yêu cầu strict
                Long matchedTransTypeId = po.getTransactionTypeId();
                TransactionTypeDTO matched = null;
                if (matchedTransTypeId != null) {
                    matched = transTypeByIdMap.get(matchedTransTypeId);
                }
                if (matched == null && StringUtils.hasText(po.getTransCode())) {
                    String clean = po.getTransCode().trim().toUpperCase();
                    matched = transTypeByCodeMap.get(clean);
                    if (matched == null) {
                        try {
                            matched = transTypeByIdMap.get(Long.parseLong(clean));
                        } catch (NumberFormatException ignored) {}
                    }
                }

                if (criteria.isStrictTransactionType()) {
                    if (CollectionUtils.isEmpty(criteria.getTransactionTypeIds())
                            || matched == null
                            || !criteria.getTransactionTypeIds().contains(matched.getId())) {
                        continue;
                    }
                }

                String matchedTransTypeCode = matched != null ? matched.getTransactionTypeCode() : null;
                String matchedTransTypeName = matched != null ? matched.getTransactionTypeName() : null;
                if (matched != null) {
                    matchedTransTypeId = matched.getId();
                }

                if (criteria.getFromDate() != null && po.getForecastDate() != null && po.getForecastDate().isBefore(criteria.getFromDate())) {
                    continue;
                }
                if (criteria.getToDate() != null && po.getForecastDate() != null && po.getForecastDate().isAfter(criteria.getToDate())) {
                    continue;
                }

                Instant todayStart = java.time.LocalDate.now().atStartOfDay(java.time.ZoneId.systemDefault()).toInstant();
                boolean isOverdue = po.getForecastDate() != null && po.getForecastDate().isBefore(todayStart);
                if (isOverdue && !criteria.isIncludeOverdue()) {
                    continue;
                }

                // Lọc theo từ khóa
                if (StringUtils.hasText(criteria.getKeyword())) {
                    String kw = criteria.getKeyword().trim().toLowerCase();
                    boolean matchedKw = (docNo != null && docNo.toLowerCase().contains(kw))
                            || (po.getDescription() != null && po.getDescription().toLowerCase().contains(kw));
                    if (!matchedKw) {
                        continue;
                    }
                }

                result.add(AvailableForecastDocumentDTO.builder()
                        .refDocumentId(refId)
                        .documentNo(docNo)
                        .source(getSource())
                        .forecastingMethod(ForecastingMethod.AP_DIRECT_DUE_DATE.name())
                        .transactionTypeId(matchedTransTypeId)
                        .transactionTypeCode(matchedTransTypeCode)
                        .transactionTypeName(matchedTransTypeName)
                        .forecastDate(po.getForecastDate())
                        .amount(po.getAmount())
                        .description(po.getDescription())
                        .overdue(isOverdue)
                        .build());
            }

            return result;
        } catch (Exception ex) {
            log.warn("Fetch PO documents error: {}", ex.getMessage());
            return Collections.emptyList();
        }
    }
}
