package com.xdp.erp.accounting.new_feature.provider;

import com.xdp.erp.accounting.model.ArTransDetails;
import com.xdp.erp.accounting.model.ArTransHeader;
import com.xdp.erp.accounting.new_feature.dto.AvailableForecastDocumentDTO;
import com.xdp.erp.accounting.repo.ArTransDetailsRepo;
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
public class ArForecastSourceProvider implements ForecastDocumentSourceProvider {

    private final ArTransHeaderRepo arTransHeaderRepo;
    private final ArTransDetailsRepo arTransDetailsRepo;
    private final ErpMdModuleService erpMdModuleService;

    @Override
    public String getSource() {
        return "AR";
    }

    @Override
    public boolean supportsNature(String nature) {
        return !StringUtils.hasText(nature) || "inflow".equalsIgnoreCase(nature.trim());
    }

    @Override
    public List<AvailableForecastDocumentDTO> fetchDocuments(DocumentSearchCriteria criteria) {
        try {
            Instant queryFromDate = criteria.getFromDate();
            List<ArTransHeader> invoices = arTransHeaderRepo.findApprovedInvoicesForForecast(
                    criteria.getCompanyId(), queryFromDate, criteria.getToDate()
            );
            if (CollectionUtils.isEmpty(invoices)) {
                return Collections.emptyList();
            }

            // Thu thập chi tiết hạch toán theo lô để dự phòng trường hợp header debitAmount/creditAmount là null
            List<Long> headerIds = invoices.stream().map(ArTransHeader::getId).filter(Objects::nonNull).collect(Collectors.toList());
            Map<Long, List<ArTransDetails>> detailsByHeaderId = new HashMap<>();
            if (!headerIds.isEmpty()) {
                List<ArTransDetails> allDetails = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdInAndStatus(criteria.getCompanyId(), headerIds, 1);
                if (!CollectionUtils.isEmpty(allDetails)) {
                    detailsByHeaderId = allDetails.stream()
                            .filter(d -> d.getArTransHeaderId() != null)
                            .collect(Collectors.groupingBy(ArTransDetails::getArTransHeaderId));
                }
            }

            // Chuẩn bị map loại giao dịch để hiển thị mã/tên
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
                log.debug("Get transaction types for AR provider error: {}", ex.getMessage());
            }

            List<AvailableForecastDocumentDTO> result = new ArrayList<>();
            for (ArTransHeader inv : invoices) {
                String docNo = inv.getDocumentNumber();
                String refId = String.valueOf(inv.getId());

                // 1. Loại trừ chứng từ đã tồn tại trong dự báo
                if (docNo != null && criteria.getExcludedDocNos() != null && criteria.getExcludedDocNos().contains(docNo.trim().toLowerCase())) {
                    continue;
                }
                if (criteria.getExcludedRefIds() != null && criteria.getExcludedRefIds().contains(refId)) {
                    continue;
                }

                // 1b. Chỉ lấy chứng từ đã được phê duyệt (transStage = 3) và không bị hủy
                if (inv.getTransStage() != null && !Integer.valueOf(3).equals(inv.getTransStage())) {
                    continue;
                }
                if (inv.getCancelStatus() != null && !Integer.valueOf(0).equals(inv.getCancelStatus())) {
                    continue;
                }

                List<ArTransDetails> details = detailsByHeaderId.getOrDefault(inv.getId(), Collections.emptyList());

                // 2. Lọc theo CashflowTypeId
                boolean matchesCashflowType = false;
                BigDecimal matchedDetailAmount = BigDecimal.ZERO;

                if (criteria.getCashflowTypeId() != null) {
                    if (Objects.equals(inv.getCashflowTypeId(), criteria.getCashflowTypeId())) {
                        matchesCashflowType = true;
                    }
                    List<ArTransDetails> matchedDetails = details.stream()
                            .filter(d -> Objects.equals(d.getCashflowTypeId(), criteria.getCashflowTypeId()))
                            .collect(Collectors.toList());
                    if (!matchedDetails.isEmpty()) {
                        matchesCashflowType = true;
                        for (ArTransDetails d : matchedDetails) {
                            BigDecimal lineAmt = d.getLocalAmount() != null ? d.getLocalAmount().abs()
                                    : (d.getBaseAmount() != null ? d.getBaseAmount().abs() : BigDecimal.ZERO);
                            matchedDetailAmount = matchedDetailAmount.add(lineAmt);
                        }
                    }
                    if (!matchesCashflowType) {
                        continue;
                    }
                }

                // 3. Tính số tiền còn lại phải thu (loại bỏ hóa đơn đã thanh toán hết)
                BigDecimal debit = inv.getDebitAmount() != null ? inv.getDebitAmount() : BigDecimal.ZERO;
                BigDecimal credit = inv.getCreditAmount() != null ? inv.getCreditAmount() : BigDecimal.ZERO;
                BigDecimal total = debit.compareTo(BigDecimal.ZERO) > 0 ? debit : credit;

                if (total.compareTo(BigDecimal.ZERO) <= 0) {
                    total = details.stream()
                            .filter(d -> (d.getRecordType() != null && d.getRecordType() == 1) || (d.getLocalAmount() != null && d.getLocalAmount().compareTo(BigDecimal.ZERO) > 0))
                            .map(d -> d.getLocalAmount() != null ? d.getLocalAmount().abs() : (d.getBaseAmount() != null ? d.getBaseAmount().abs() : BigDecimal.ZERO))
                            .reduce(BigDecimal.ZERO, BigDecimal::add);
                }

                BigDecimal paid = inv.getPaymentAmount() != null ? inv.getPaymentAmount() : BigDecimal.ZERO;
                BigDecimal remaining = total.subtract(paid);

                if (matchedDetailAmount.compareTo(BigDecimal.ZERO) > 0 && matchedDetailAmount.compareTo(total) < 0) {
                    if (paid.compareTo(BigDecimal.ZERO) > 0 && total.compareTo(BigDecimal.ZERO) > 0) {
                        remaining = matchedDetailAmount.subtract(paid.multiply(matchedDetailAmount).divide(total, 2, java.math.RoundingMode.HALF_UP));
                    } else {
                        remaining = matchedDetailAmount;
                    }
                }

                if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }

                // 4. Xác định ngày dự kiến thu tiền (dueDate -> baseLineDate -> postingDate -> docDate -> createDate)
                Instant fDate = inv.getDueDate();
                if (fDate == null) fDate = inv.getBaseLineDate();
                if (fDate == null) fDate = inv.getPostingDate();
                if (fDate == null) fDate = inv.getDocDate();
                if (fDate == null) fDate = inv.getCreateDate();

                if (criteria.getFromDate() != null && fDate != null && fDate.isBefore(criteria.getFromDate())) {
                    continue;
                }
                if (criteria.getToDate() != null && fDate != null && fDate.isAfter(criteria.getToDate())) {
                    continue;
                }

                Instant todayStart = java.time.LocalDate.now().atStartOfDay(java.time.ZoneId.systemDefault()).toInstant();
                boolean isOverdue = fDate != null && fDate.isBefore(todayStart);
                if (isOverdue && !criteria.isIncludeOverdue()) {
                    continue;
                }

                // 5. Lọc từ khóa
                if (StringUtils.hasText(criteria.getKeyword())) {
                    String kw = criteria.getKeyword().trim().toLowerCase();
                    boolean matched = (docNo != null && docNo.toLowerCase().contains(kw))
                            || (inv.getDescription() != null && inv.getDescription().toLowerCase().contains(kw));
                    if (!matched) {
                        continue;
                    }
                }

                TransactionTypeDTO transType = inv.getTransactionTypeId() != null ? transTypeMap.get(inv.getTransactionTypeId()) : null;

                result.add(AvailableForecastDocumentDTO.builder()
                        .refDocumentId(refId)
                        .documentNo(docNo)
                        .source(getSource())
                        .forecastingMethod(ForecastingMethod.AR_DIRECT_DUE_DATE.name())
                        .transactionTypeId(inv.getTransactionTypeId())
                        .transactionTypeCode(transType != null ? transType.getTransactionTypeCode() : null)
                        .transactionTypeName(transType != null ? transType.getTransactionTypeName() : null)
                        .partnerId(inv.getCustomerId())
                        .forecastDate(fDate)
                        .amount(remaining)
                        .description(inv.getDescription())
                        .overdue(isOverdue)
                        .build());
            }

            return result;
        } catch (Exception ex) {
            log.warn("Fetch AR documents error: {}", ex.getMessage());
            return Collections.emptyList();
        }
    }
}
