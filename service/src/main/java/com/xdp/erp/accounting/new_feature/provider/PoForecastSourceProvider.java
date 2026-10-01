package com.xdp.erp.accounting.new_feature.provider;

import com.xdp.erp.accounting.model.ApTransHeader;
import com.xdp.erp.accounting.new_feature.client.ScmPoShareService;
import com.xdp.erp.accounting.new_feature.dto.AvailableForecastDocumentDTO;
import com.xdp.erp.accounting.new_feature.dto.ExternalOrderForecastDto;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.erp.accounting.new_feature.helper.ForecastDocumentFilterUtils;
import com.xdp.erp.accounting.new_feature.helper.ForecastOrderFilterUtils;
import com.xdp.erp.accounting.repo.ApTransHeaderRepo;
import com.xdp.erp.accounting.service.ErpMdModuleService;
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
            Instant queryFromDate = criteria.isIncludeOverdue() ? null : criteria.getFromDate();

            // 1. Thu thập các hóa đơn AP đã duyệt để xác định số tiền đã lập hóa đơn theo từng PO
            List<ApTransHeader> apInvoices = apTransHeaderRepo.findApprovedInvoicesForForecast(
                    criteria.getCompanyId(), null, criteria.getToDate()
            );
            Map<String, Set<ApTransHeader>> invoicesByPoKey = ForecastOrderFilterUtils.indexInvoicesByOrderKey(
                    apInvoices, ApTransHeader::getReferenceDocument, ApTransHeader::getPurchaseOrderIds
            );

            // 2. Gọi SCM lấy đơn mua hàng PO đã duyệt (chỉ loại trừ các ID mà người dùng chủ động bỏ chọn trên giao diện)
            Set<String> excludedRefIds = !CollectionUtils.isEmpty(criteria.getExcludedRefIds())
                    ? new HashSet<>(criteria.getExcludedRefIds()) : Collections.emptySet();

            List<ExternalOrderForecastDto> openPos = scmPoShareService.fetchApprovedPurchaseOrders(
                    criteria.getCompanyId(), criteria.getUid(), queryFromDate, criteria.getToDate(), excludedRefIds
            );
            if (CollectionUtils.isEmpty(openPos)) {
                return Collections.emptyList();
            }

            Instant todayStart = DateTimeUtils.getTodayStartInstant();
            List<AvailableForecastDocumentDTO> result = new ArrayList<>();
            for (ExternalOrderForecastDto po : openPos) {
                if (po.getAmount() == null || po.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }

                String docNo = po.getOrderCode();
                String refId = po.getOrderId();

                // Loại trừ chứng từ đã có trên giao diện
                if (ForecastDocumentFilterUtils.isExcluded(docNo, refId, criteria.getExcludedDocNos(), criteria.getExcludedRefIds())) {
                    continue;
                }

                // Chỉ lấy chứng từ đã phê duyệt, loại bỏ các đơn bị hủy/từ chối/nháp
                if (!ForecastOrderFilterUtils.isOrderActiveAndApproved(po.getStatus())) {
                    continue;
                }

                // Lọc theo loại dòng tiền:
                // 1. Nếu đơn PO có gắn loại dòng tiền: phải khớp với criteria
                if (po.getCashflowTypeId() != null && criteria.getCashflowTypeId() != null) {
                    if (!Objects.equals(po.getCashflowTypeId(), criteria.getCashflowTypeId())) {
                        continue;
                    }
                }
                if (StringUtils.hasText(po.getCashflowTypeCode()) && StringUtils.hasText(criteria.getCashflowTypeCode())) {
                    if (!po.getCashflowTypeCode().equalsIgnoreCase(criteria.getCashflowTypeCode().trim())) {
                        continue;
                    }
                }

                // 2. Nếu đơn PO CHƯA ĐƯỢC GẮN loại dòng tiền (cashflowTypeId == null):
                // Chỉ nhận vào các chỉ tiêu mua hàng, tránh bị gán bừa bãi vào tất cả các loại dòng tiền khác (chi tiền điện, chi tiền gửi...)
                if (po.getCashflowTypeId() == null && !StringUtils.hasText(po.getCashflowTypeCode())) {
                    if (!ForecastOrderFilterUtils.isOrderApplicableForKeywords(criteria, getSource(), ForecastOrderFilterUtils.PO_APPLICABLE_KEYWORDS)) {
                        continue;
                    }
                }

                // Tính toán số tiền đã lập hóa đơn AP cho đơn PO này
                Set<ApTransHeader> matchedInvoices = new HashSet<>();
                if (refId != null && invoicesByPoKey.containsKey(refId.trim())) {
                    matchedInvoices.addAll(invoicesByPoKey.get(refId.trim()));
                }
                if (docNo != null && invoicesByPoKey.containsKey(docNo.trim())) {
                    matchedInvoices.addAll(invoicesByPoKey.get(docNo.trim()));
                }

                BigDecimal billedAmount = ForecastOrderFilterUtils.calculateBilledAmount(
                        matchedInvoices,
                        inv -> {
                            BigDecimal credit = inv.getCreditAmount() != null ? inv.getCreditAmount() : BigDecimal.ZERO;
                            BigDecimal debit = inv.getDebitAmount() != null ? inv.getDebitAmount() : BigDecimal.ZERO;
                            return credit.compareTo(BigDecimal.ZERO) > 0 ? credit : debit;
                        },
                        ApTransHeader::getPostingType
                );

                // Số tiền dự chi còn lại của PO = Tổng giá trị PO - Số tiền đã lập hóa đơn AP
                BigDecimal unbilledAmount = ForecastOrderFilterUtils.calculateUnbilledAmount(po.getAmount(), billedAmount);
                if (unbilledAmount == null) {
                    // Đã lập hóa đơn toàn bộ, hóa đơn AP sẽ đại diện cho dòng tiền dự báo này
                    continue;
                }

                ForecastDocumentFilterUtils.DateEvaluationResult dateEval = ForecastDocumentFilterUtils.evaluateForecastDate(
                        po.getForecastDate(), criteria.getFromDate(), criteria.getToDate(), criteria.isIncludeOverdue(), todayStart
                );
                if (dateEval == null) {
                    continue;
                }
                Instant fDate = dateEval.getEffectiveDate();
                boolean isOverdue = dateEval.isOverdue();

                // Lọc theo từ khóa
                if (!ForecastDocumentFilterUtils.matchesKeyword(criteria.getKeyword(), docNo, po.getDescription(), null)) {
                    continue;
                }

                result.add(AvailableForecastDocumentDTO.builder()
                        .refDocumentId(refId)
                        .documentNo(docNo)
                        .source(getSource())
                        .forecastingMethod(ForecastingMethod.AP_DIRECT_DUE_DATE.name())
                        .forecastDate(fDate)
                        .amount(unbilledAmount)
                        .originalAmount(po.getAmount())
                        .description(po.getDescription())
                        .overdue(isOverdue)
                        .currencyId(po.getCurrencyId())
                        .currencyCode(po.getCurrencyCode())
                        .exchangeRate(po.getExchangeRate())
                        .build());
            }

            return result;
        } catch (Exception ex) {
            log.warn("Fetch PO documents error: {}", ex.getMessage());
            return Collections.emptyList();
        }
    }
}
