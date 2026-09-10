package com.xdp.erp.accounting.new_feature.provider;

import com.xdp.erp.accounting.model.ArTransHeader;
import com.xdp.erp.accounting.new_feature.client.ScmSoShareService;
import com.xdp.erp.accounting.new_feature.dto.AvailableForecastDocumentDTO;
import com.xdp.erp.accounting.new_feature.dto.ExternalOrderForecastDto;
import com.xdp.erp.accounting.repo.ArTransHeaderRepo;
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
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
public class SoForecastSourceProvider implements ForecastDocumentSourceProvider {

    private final ScmSoShareService scmSoShareService;
    private final ArTransHeaderRepo arTransHeaderRepo;
    private final ErpMdModuleService erpMdModuleService;

    @Override
    public String getSource() {
        return "SO";
    }

    @Override
    public boolean supportsNature(String nature) {
        return !StringUtils.hasText(nature) || "inflow".equalsIgnoreCase(nature.trim());
    }

    @Override
    public List<AvailableForecastDocumentDTO> fetchDocuments(DocumentSearchCriteria criteria) {
        try {
            Instant queryFromDate = criteria.getFromDate();

            // 1. Thu thập các SO ID đã có hóa đơn AR hoặc đã nằm trong danh sách loại trừ
            Set<String> referencedSoIds = new HashSet<>();
            if (!CollectionUtils.isEmpty(criteria.getExcludedRefIds())) {
                referencedSoIds.addAll(criteria.getExcludedRefIds());
            }

            List<ArTransHeader> arInvoices = arTransHeaderRepo.findApprovedInvoicesForForecast(
                    criteria.getCompanyId(), null, criteria.getToDate()
            );
            if (!CollectionUtils.isEmpty(arInvoices)) {
                for (ArTransHeader inv : arInvoices) {
                    if (StringUtils.hasText(inv.getReferenceDocument())) {
                        referencedSoIds.add(inv.getReferenceDocument().trim());
                    }
                    if (StringUtils.hasText(inv.getDeliveryOrderIds())) {
                        for (String doId : inv.getDeliveryOrderIds().split("[,;\\s]+")) {
                            if (StringUtils.hasText(doId)) {
                                referencedSoIds.add(doId.trim());
                            }
                        }
                    }
                }
            }

            // 2. Gọi SCM lấy đơn bán hàng SO đã duyệt chưa có hóa đơn
            List<ExternalOrderForecastDto> openSos = scmSoShareService.fetchApprovedSalesOrders(
                    criteria.getCompanyId(), criteria.getUid(), queryFromDate, criteria.getToDate(), referencedSoIds
            );
            if (CollectionUtils.isEmpty(openSos)) {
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
            for (ExternalOrderForecastDto so : openSos) {
                if (so.getAmount() == null || so.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }

                String docNo = so.getOrderCode();
                String refId = so.getOrderId();

                // Loại trừ chứng từ đã có
                if (docNo != null && criteria.getExcludedDocNos() != null && criteria.getExcludedDocNos().contains(docNo.trim().toLowerCase())) {
                    continue;
                }
                if (refId != null && criteria.getExcludedRefIds() != null && criteria.getExcludedRefIds().contains(refId.trim())) {
                    continue;
                }

                // Lọc theo Loại giao dịch nếu có yêu cầu strict
                Long matchedTransTypeId = so.getTransactionTypeId();
                TransactionTypeDTO matched = null;
                if (matchedTransTypeId != null) {
                    matched = transTypeByIdMap.get(matchedTransTypeId);
                }
                if (matched == null && StringUtils.hasText(so.getTransCode())) {
                    String clean = so.getTransCode().trim().toUpperCase();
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

                if (criteria.getFromDate() != null && so.getForecastDate() != null && so.getForecastDate().isBefore(criteria.getFromDate())) {
                    continue;
                }
                if (criteria.getToDate() != null && so.getForecastDate() != null && so.getForecastDate().isAfter(criteria.getToDate())) {
                    continue;
                }

                Instant todayStart = java.time.LocalDate.now().atStartOfDay(java.time.ZoneId.systemDefault()).toInstant();
                boolean isOverdue = so.getForecastDate() != null && so.getForecastDate().isBefore(todayStart);
                if (isOverdue && !criteria.isIncludeOverdue()) {
                    continue;
                }

                // Lọc theo từ khóa
                if (StringUtils.hasText(criteria.getKeyword())) {
                    String kw = criteria.getKeyword().trim().toLowerCase();
                    boolean matchedKw = (docNo != null && docNo.toLowerCase().contains(kw))
                            || (so.getDescription() != null && so.getDescription().toLowerCase().contains(kw));
                    if (!matchedKw) {
                        continue;
                    }
                }

                result.add(AvailableForecastDocumentDTO.builder()
                        .refDocumentId(refId)
                        .documentNo(docNo)
                        .source(getSource())
                        .forecastingMethod(ForecastingMethod.AR_DIRECT_DUE_DATE.name())
                        .transactionTypeId(matchedTransTypeId)
                        .transactionTypeCode(matchedTransTypeCode)
                        .transactionTypeName(matchedTransTypeName)
                        .forecastDate(so.getForecastDate())
                        .amount(so.getAmount())
                        .description(so.getDescription())
                        .overdue(isOverdue)
                        .build());
            }

            return result;
        } catch (Exception ex) {
            log.warn("Fetch SO documents error: {}", ex.getMessage());
            return Collections.emptyList();
        }
    }
}
