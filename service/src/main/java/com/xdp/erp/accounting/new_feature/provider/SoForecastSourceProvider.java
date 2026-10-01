package com.xdp.erp.accounting.new_feature.provider;

import com.xdp.erp.accounting.model.ArTransHeader;
import com.xdp.erp.accounting.new_feature.client.ScmSoShareService;
import com.xdp.erp.accounting.new_feature.dto.AvailableForecastDocumentDTO;
import com.xdp.erp.accounting.new_feature.dto.ExternalOrderForecastDto;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.erp.accounting.new_feature.helper.ForecastDocumentFilterUtils;
import com.xdp.erp.accounting.new_feature.helper.ForecastOrderFilterUtils;
import com.xdp.erp.accounting.repo.ArTransHeaderRepo;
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
            Instant queryFromDate = criteria.isIncludeOverdue() ? null : criteria.getFromDate();

            // 1. Thu thập các hóa đơn AR đã duyệt để xác định số tiền đã lập hóa đơn theo từng SO
            List<ArTransHeader> arInvoices = arTransHeaderRepo.findApprovedInvoicesForForecast(
                    criteria.getCompanyId(), null, criteria.getToDate()
            );
            Map<String, Set<ArTransHeader>> invoicesBySoKey = ForecastOrderFilterUtils.indexInvoicesByOrderKey(
                    arInvoices, ArTransHeader::getReferenceDocument, ArTransHeader::getDeliveryOrderIds
            );

            // 2. Gọi SCM lấy đơn bán hàng SO đã duyệt (chỉ loại trừ các ID mà người dùng chủ động bỏ chọn trên giao diện)
            Set<String> excludedRefIds = !CollectionUtils.isEmpty(criteria.getExcludedRefIds())
                    ? new HashSet<>(criteria.getExcludedRefIds()) : Collections.emptySet();

            List<ExternalOrderForecastDto> openSos = scmSoShareService.fetchApprovedSalesOrders(
                    criteria.getCompanyId(), criteria.getUid(), queryFromDate, criteria.getToDate(), excludedRefIds
            );
            if (CollectionUtils.isEmpty(openSos)) {
                return Collections.emptyList();
            }

            Instant todayStart = DateTimeUtils.getTodayStartInstant();
            List<AvailableForecastDocumentDTO> result = new ArrayList<>();
            for (ExternalOrderForecastDto so : openSos) {
                if (so.getAmount() == null || so.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }

                String docNo = so.getOrderCode();
                String refId = so.getOrderId();

                // Loại trừ chứng từ đã có trên giao diện
                if (ForecastDocumentFilterUtils.isExcluded(docNo, refId, criteria.getExcludedDocNos(), criteria.getExcludedRefIds())) {
                    continue;
                }

                // Chỉ lấy chứng từ đã phê duyệt, loại bỏ các đơn bị hủy/từ chối/nháp
                if (!ForecastOrderFilterUtils.isOrderActiveAndApproved(so.getStatus())) {
                    continue;
                }

                // Lọc theo loại dòng tiền:
                // 1. Nếu đơn SO có gắn loại dòng tiền: phải khớp với criteria
                if (so.getCashflowTypeId() != null && criteria.getCashflowTypeId() != null) {
                    if (!Objects.equals(so.getCashflowTypeId(), criteria.getCashflowTypeId())) {
                        continue;
                    }
                }
                if (StringUtils.hasText(so.getCashflowTypeCode()) && StringUtils.hasText(criteria.getCashflowTypeCode())) {
                    if (!so.getCashflowTypeCode().equalsIgnoreCase(criteria.getCashflowTypeCode().trim())) {
                        continue;
                    }
                }

                // 2. Nếu đơn SO CHƯA ĐƯỢC GẮN loại dòng tiền (cashflowTypeId == null):
                // Chỉ nhận vào các chỉ tiêu bán hàng, tránh bị gán bừa bãi vào tất cả các loại dòng tiền thu khác
                if (so.getCashflowTypeId() == null && !StringUtils.hasText(so.getCashflowTypeCode())) {
                    if (!ForecastOrderFilterUtils.isOrderApplicableForKeywords(criteria, getSource(), ForecastOrderFilterUtils.SO_APPLICABLE_KEYWORDS)) {
                        continue;
                    }
                }

                // Tính toán số tiền đã lập hóa đơn AR cho đơn SO này
                Set<ArTransHeader> matchedInvoices = new HashSet<>();
                if (refId != null && invoicesBySoKey.containsKey(refId.trim())) {
                    matchedInvoices.addAll(invoicesBySoKey.get(refId.trim()));
                }
                if (docNo != null && invoicesBySoKey.containsKey(docNo.trim())) {
                    matchedInvoices.addAll(invoicesBySoKey.get(docNo.trim()));
                }

                BigDecimal billedAmount = ForecastOrderFilterUtils.calculateBilledAmount(
                        matchedInvoices,
                        inv -> {
                            BigDecimal debit = inv.getDebitAmount() != null ? inv.getDebitAmount() : BigDecimal.ZERO;
                            BigDecimal credit = inv.getCreditAmount() != null ? inv.getCreditAmount() : BigDecimal.ZERO;
                            return debit.compareTo(BigDecimal.ZERO) > 0 ? debit : credit;
                        },
                        ArTransHeader::getPostingType
                );

                // Số tiền dự thu còn lại của SO = Tổng giá trị SO - Số tiền đã lập hóa đơn AR
                BigDecimal unbilledAmount = ForecastOrderFilterUtils.calculateUnbilledAmount(so.getAmount(), billedAmount);
                if (unbilledAmount == null) {
                    // Đã lập hóa đơn toàn bộ, hóa đơn AR sẽ đại diện cho dòng tiền dự báo này
                    continue;
                }

                ForecastDocumentFilterUtils.DateEvaluationResult dateEval = ForecastDocumentFilterUtils.evaluateForecastDate(
                        so.getForecastDate(), criteria.getFromDate(), criteria.getToDate(), criteria.isIncludeOverdue(), todayStart
                );
                if (dateEval == null) {
                    continue;
                }
                Instant fDate = dateEval.getEffectiveDate();
                boolean isOverdue = dateEval.isOverdue();

                // Lọc theo từ khóa
                if (!ForecastDocumentFilterUtils.matchesKeyword(criteria.getKeyword(), docNo, so.getDescription(), null)) {
                    continue;
                }

                result.add(AvailableForecastDocumentDTO.builder()
                        .refDocumentId(refId)
                        .documentNo(docNo)
                        .source(getSource())
                        .forecastingMethod(ForecastingMethod.AR_DIRECT_DUE_DATE.name())
                        .forecastDate(fDate)
                        .amount(unbilledAmount)
                        .originalAmount(so.getAmount())
                        .description(so.getDescription())
                        .overdue(isOverdue)
                        .currencyId(so.getCurrencyId())
                        .currencyCode(so.getCurrencyCode())
                        .exchangeRate(so.getExchangeRate())
                        .build());
            }

            return result;
        } catch (Exception ex) {
            log.warn("Fetch SO documents error: {}", ex.getMessage());
            return Collections.emptyList();
        }
    }
}
