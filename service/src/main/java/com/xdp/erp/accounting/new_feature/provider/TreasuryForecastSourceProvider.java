package com.xdp.erp.accounting.new_feature.provider;

import com.xdp.erp.accounting.new_feature.dto.AvailableForecastDocumentDTO;
import com.xdp.erp.accounting.new_feature.helper.ForecastDocumentFilterUtils;
import com.xdp.erp.accounting.new_feature.model.TreasuryForecast;
import com.xdp.erp.accounting.new_feature.model.TreasuryPayment;
import com.xdp.erp.accounting.new_feature.model.TreasuryProfile;
import com.xdp.erp.accounting.new_feature.repo.TreasuryForecastRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryPaymentRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryProfileRepo;
import com.xdp.erp.accounting.new_feature.utils.CashflowCommonUtils;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.md.sdk.enums.ForecastingMethod;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Component
@Slf4j
public class TreasuryForecastSourceProvider implements ForecastDocumentSourceProvider {

    protected final TreasuryPaymentRepo treasuryPaymentRepo;
    protected final TreasuryForecastRepo treasuryForecastRepo;
    protected final TreasuryProfileRepo treasuryProfileRepo;

    @Autowired
    public TreasuryForecastSourceProvider(TreasuryPaymentRepo treasuryPaymentRepo,
                                          @Autowired(required = false) TreasuryForecastRepo treasuryForecastRepo,
                                          @Autowired(required = false) TreasuryProfileRepo treasuryProfileRepo) {
        this.treasuryPaymentRepo = treasuryPaymentRepo;
        this.treasuryForecastRepo = treasuryForecastRepo;
        this.treasuryProfileRepo = treasuryProfileRepo;
    }

    public TreasuryForecastSourceProvider(TreasuryPaymentRepo treasuryPaymentRepo) {
        this(treasuryPaymentRepo, null, null);
    }

    @Override
    public String getSource() {
        return "LOAN";
    }

    /**
     * Loại hồ sơ mặc định:
     * 0: Đi vay (LOAN)
     * 1: Cho vay (LENDING)
     */
    protected int getTargetTreasuryType() {
        return 0;
    }

    protected int resolveTargetType(DocumentSearchCriteria criteria) {
        if (criteria != null && StringUtils.hasText(criteria.getSource())) {
            String s = criteria.getSource().trim().toUpperCase();
            if ("LENDING".equals(s) || "LENDING_SCHEDULE".equals(s)) {
                return 1;
            }
            if ("LOAN".equals(s) || "LOAN_SCHEDULE".equals(s)) {
                return 0;
            }
        }
        return getTargetTreasuryType();
    }

    @Override
    public boolean supportsNature(String nature) {
        // Treasury hỗ trợ cả Thu (Giải ngân đi vay, thu nợ cho vay) và Chi (Trả nợ gốc/lãi, giải ngân cho vay)
        return true;
    }

    @Override
    public List<AvailableForecastDocumentDTO> fetchDocuments(DocumentSearchCriteria criteria) {
        List<AvailableForecastDocumentDTO> result = new ArrayList<>();
        Instant todayStart = DateTimeUtils.getTodayStartInstant();
        Instant queryFromDate = criteria.isIncludeOverdue() ? null : criteria.getFromDate();

        // 1. Quét lịch dự báo định kỳ từ bảng treasury_forecast (lịch trả nợ gốc/lãi các khoản vay & tiền gửi)
        fetchFromTreasuryForecast(criteria, queryFromDate, todayStart, result);

        // 2. Quét các khoản giải ngân khoản vay từ bảng treasury_profile
        fetchFromTreasuryDisbursements(criteria, queryFromDate, todayStart, result);

        // 3. Quét các lệnh/phiếu thanh toán ngân quỹ đã duyệt từ bảng treasury_payment
        fetchFromTreasuryPayments(criteria, queryFromDate, todayStart, result);

        return result;
    }

    private void fetchFromTreasuryForecast(DocumentSearchCriteria criteria, Instant queryFromDate, Instant todayStart, List<AvailableForecastDocumentDTO> result) {
        if (treasuryForecastRepo == null) {
            return;
        }
        try {
            List<TreasuryForecast> forecasts = treasuryForecastRepo.findForecastsForCashflow(
                    criteria.getCompanyId(), queryFromDate, criteria.getToDate()
            );
            if (CollectionUtils.isEmpty(forecasts)) {
                return;
            }

            Set<Long> profileIds = forecasts.stream()
                    .map(TreasuryForecast::getTreasuryProfileId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());

            Map<Long, TreasuryProfile> profileMap = Collections.emptyMap();
            if (treasuryProfileRepo != null && !profileIds.isEmpty()) {
                profileMap = treasuryProfileRepo.findAllById(profileIds).stream()
                        .collect(Collectors.toMap(TreasuryProfile::getId, p -> p, (a, b) -> a));
            }

            int targetType = resolveTargetType(criteria);

            for (TreasuryForecast tf : forecasts) {
                TreasuryProfile tp = profileMap.get(tf.getTreasuryProfileId());
                int tType = (tp != null && tp.getTreasuryType() != null) ? tp.getTreasuryType() : 0;
                if (tType != targetType) {
                    continue;
                }

                String profileCode = (tp != null && StringUtils.hasText(tp.getCode())) ? tp.getCode() : "TF-" + tf.getTreasuryProfileId();
                String docNo = profileCode + " - Kỳ " + (tf.getInstallmentNo() != null ? tf.getInstallmentNo() : 1);
                String refId = String.valueOf(tf.getId());

                // 1. Loại trừ chứng từ đã có trong dự báo
                if (ForecastDocumentFilterUtils.isExcluded(docNo, refId, criteria.getExcludedDocNos(), criteria.getExcludedRefIds())) {
                    continue;
                }

                // 1b. Chỉ lấy từ hồ sơ vay hoạt động và đã được phê duyệt (treasuryProfileState = 3)
                if (tp == null) {
                    continue;
                }
                if (tp.getStatus() != null && !Integer.valueOf(1).equals(tp.getStatus())) {
                    continue;
                }
                if (tp.getTreasuryProfileState() != null && !Integer.valueOf(3).equals(tp.getTreasuryProfileState())) {
                    continue;
                }
                if (tp.getState() != null) {
                    String pState = tp.getState().trim().toUpperCase();
                    if (pState.contains("CANCEL") || pState.contains("REJECT")) {
                        continue;
                    }
                }

                // Trạng thái kỳ thanh toán: bỏ qua status != 1, PAID và CANCELLED
                if (tf.getStatus() != null && !Integer.valueOf(1).equals(tf.getStatus())) {
                    continue;
                }
                if (tf.getState() != null) {
                    String stateUpper = tf.getState().trim().toUpperCase();
                    if ("PAID".equals(stateUpper) || stateUpper.contains("CANCEL")) {
                        continue;
                    }
                }

                // 2. Tính chất:
                // targetType = 0 (Đi vay): Lịch trả nợ là "outflow" (Chi trả nợ)
                // targetType = 1 (Cho vay): Lịch thu nợ là "inflow" (Thu hồi nợ)
                String itemNature = (targetType == 1) ? "inflow" : "outflow";

                if (StringUtils.hasText(criteria.getNature())) {
                    if (!criteria.getNature().trim().equalsIgnoreCase(itemNature)) {
                        continue;
                    }
                }

                // 2b. Lọc theo cashflowTypeId nếu có
                if (criteria.getCashflowTypeId() != null && tp != null && tp.getCashFlowTypeId() != null) {
                    boolean matchesCfId = criteria.getCashflowTypeId().equals(tp.getCashFlowTypeId());
                    boolean isLoanRelated = criteria.getCashflowTypeCode() != null
                            && criteria.getCashflowTypeCode().toUpperCase().contains("VAY");
                    if (!matchesCfId && !isLoanRelated) {
                        continue;
                    }
                }

                // 3. Ngày chứng từ và kiểm tra quá hạn
                Instant rawDate = tf.getPaymentDate() != null ? tf.getPaymentDate()
                        : (tf.getPeriodTo() != null ? tf.getPeriodTo() : tf.getEffectiveDate());
                ForecastDocumentFilterUtils.DateEvaluationResult dateEval = ForecastDocumentFilterUtils.evaluateForecastDate(
                        rawDate, criteria.getFromDate(), criteria.getToDate(), criteria.isIncludeOverdue(), todayStart
                );
                if (dateEval == null) {
                    continue;
                }
                Instant pDate = dateEval.getEffectiveDate();
                boolean isOverdue = dateEval.isOverdue();

                // 4. Số tiền: Ưu tiên remainingAmount, fallback totalDue, fallback principalDue
                BigDecimal amount = tf.getRemainingAmount();
                if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
                    amount = tf.getTotalDue();
                }
                if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
                    amount = tf.getPrincipalDue();
                }

                // Nếu chỉ định cụ thể nợ gốc hoặc lãi
                if (criteria.getCashflowTypeCode() != null) {
                    String cfCodeUpper = criteria.getCashflowTypeCode().toUpperCase();
                    if (cfCodeUpper.contains("GOC") && tf.getPrincipalDue() != null && tf.getPrincipalDue().compareTo(BigDecimal.ZERO) > 0) {
                        amount = tf.getPrincipalDue();
                    } else if (cfCodeUpper.contains("LAI") && tf.getInterestDue() != null && tf.getInterestDue().compareTo(BigDecimal.ZERO) > 0) {
                        amount = tf.getInterestDue();
                    }
                }

                if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }

                String partnerName = tp != null ? tp.getName() : null;
                String desc = StringUtils.hasText(tf.getDescription()) ? tf.getDescription()
                        : (tp != null ? tp.getName() + " (Kỳ " + tf.getInstallmentNo() + ")" : "Kỳ " + tf.getInstallmentNo());

                // 5. Lọc từ khóa
                if (!ForecastDocumentFilterUtils.matchesKeyword(criteria.getKeyword(), docNo, desc, partnerName)) {
                    continue;
                }

                String src = (targetType == 1) ? "LENDING_SCHEDULE" : "LOAN_SCHEDULE";
                String method = (targetType == 1)
                        ? ForecastingMethod.LENDING_AMORTIZATION_SCHEDULE.name()
                        : ForecastingMethod.LOAN_AMORTIZATION_SCHEDULE.name();

                result.add(AvailableForecastDocumentDTO.builder()
                        .refDocumentId(refId)
                        .documentNo(docNo)
                        .source(src)
                        .nature(itemNature)
                        .forecastingMethod(method)
                        .partnerName(partnerName)
                        .forecastDate(pDate)
                        .amount(amount)
                        .description(desc)
                        .overdue(isOverdue)
                        .currencyId(tp != null ? tp.getCurrencyId() : null)
                        .exchangeRate(tp != null ? tp.getExchangeRate() : null)
                        .originalAmount(amount)
                        .build());
            }
        } catch (Exception ex) {
            log.warn("Fetch documents from treasury_forecast error: {}", ex.getMessage());
        }
    }

    private void fetchFromTreasuryDisbursements(DocumentSearchCriteria criteria, Instant queryFromDate, Instant todayStart, List<AvailableForecastDocumentDTO> result) {
        if (treasuryProfileRepo == null) {
            return;
        }
        try {
            List<TreasuryProfile> disbProfiles = treasuryProfileRepo.findApprovedDisbursementsForForecast(
                    criteria.getCompanyId(), queryFromDate, criteria.getToDate()
            );
            if (CollectionUtils.isEmpty(disbProfiles)) {
                return;
            }

            int targetType = resolveTargetType(criteria);

            for (TreasuryProfile tp : disbProfiles) {
                int tType = tp.getTreasuryType() != null ? tp.getTreasuryType() : 0;
                if (tType != targetType) {
                    continue;
                }

                String actionLabel = (targetType == 1) ? " - Giải ngân cho vay" : " - Giải ngân";
                String docNo = tp.getCode() + actionLabel;
                String refId = "DISB_" + tp.getId();

                if (ForecastDocumentFilterUtils.isExcluded(docNo, refId, criteria.getExcludedDocNos(), criteria.getExcludedRefIds())) {
                    continue;
                }

                // Chỉ lấy hồ sơ vay/cho vay hoạt động (status = 1) và đã được phê duyệt (treasuryProfileState = 3)
                if (!CashflowCommonUtils.isApprovedTreasuryProfile(tp)) {
                    continue;
                }

                // Đi vay (0) giải ngân là Thu (inflow - tiền vào tk công ty); Cho vay (1) giải ngân là Chi (outflow - tiền xuất cho đối tác vay)
                String itemNature = (targetType == 1) ? "outflow" : "inflow";

                if (StringUtils.hasText(criteria.getNature())) {
                    if (!criteria.getNature().trim().equalsIgnoreCase(itemNature)) {
                        continue;
                    }
                }

                if (criteria.getCashflowTypeId() != null && tp.getCashFlowTypeId() != null) {
                    if (!criteria.getCashflowTypeId().equals(tp.getCashFlowTypeId())) {
                        continue;
                    }
                }

                Instant rawDate = tp.getDisbursementDate();
                ForecastDocumentFilterUtils.DateEvaluationResult dateEval = ForecastDocumentFilterUtils.evaluateForecastDate(
                        rawDate, criteria.getFromDate(), criteria.getToDate(), criteria.isIncludeOverdue(), todayStart
                );
                if (dateEval == null) {
                    continue;
                }
                Instant pDate = dateEval.getEffectiveDate();
                boolean isOverdue = dateEval.isOverdue();

                BigDecimal amount = tp.getAmount();
                if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }

                String partnerName = tp.getName();
                String descPrefix = (targetType == 1) ? "Giải ngân khoản cho vay " : "Giải ngân khoản vay ";
                String desc = descPrefix + tp.getCode() + (StringUtils.hasText(tp.getName()) ? " - " + tp.getName() : "");

                if (!ForecastDocumentFilterUtils.matchesKeyword(criteria.getKeyword(), docNo, desc, partnerName)) {
                    continue;
                }

                String src = (targetType == 1) ? "LENDING" : "LOAN";
                String method = (targetType == 1)
                        ? ForecastingMethod.AP_DIRECT_DUE_DATE.name()
                        : ForecastingMethod.AR_DIRECT_DUE_DATE.name();

                result.add(AvailableForecastDocumentDTO.builder()
                        .refDocumentId(refId)
                        .documentNo(docNo)
                        .source(src)
                        .nature(itemNature)
                        .forecastingMethod(method)
                        .partnerName(partnerName)
                        .forecastDate(pDate)
                        .amount(amount)
                        .description(desc)
                        .overdue(isOverdue)
                        .currencyId(tp.getCurrencyId())
                        .exchangeRate(tp.getExchangeRate())
                        .originalAmount(amount)
                        .build());
            }
        } catch (Exception ex) {
            log.warn("Fetch documents from treasury_profile disbursements error: {}", ex.getMessage());
        }
    }

    private void fetchFromTreasuryPayments(DocumentSearchCriteria criteria, Instant queryFromDate, Instant todayStart, List<AvailableForecastDocumentDTO> result) {
        if (treasuryPaymentRepo == null) {
            return;
        }
        try {
            List<TreasuryPayment> payments = treasuryPaymentRepo.findApprovedPaymentsForForecast(
                    criteria.getCompanyId(), queryFromDate, criteria.getToDate()
            );
            if (CollectionUtils.isEmpty(payments)) {
                return;
            }

            int targetType = resolveTargetType(criteria);

            Set<Long> paymentProfileIds = payments.stream()
                    .map(TreasuryPayment::getTreasuryProfileId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            Map<Long, TreasuryProfile> profileMap = Collections.emptyMap();
            if (treasuryProfileRepo != null && !paymentProfileIds.isEmpty()) {
                profileMap = treasuryProfileRepo.findAllById(paymentProfileIds).stream()
                        .collect(Collectors.toMap(TreasuryProfile::getId, p -> p, (a, b) -> a));
            }

            for (TreasuryPayment tp : payments) {
                // Xác định nghiệp vụ payment: 0 (LOAN) hoặc 1 (LENDING)
                int paymentProfileType = 0;
                if (tp.getTreasuryProfileId() != null && profileMap.containsKey(tp.getTreasuryProfileId())) {
                    TreasuryProfile profile = profileMap.get(tp.getTreasuryProfileId());
                    paymentProfileType = (profile != null && profile.getTreasuryType() != null) ? profile.getTreasuryType() : 0;
                } else if (tp.getCustomerId() != null && tp.getVendorId() == null) {
                    paymentProfileType = 1;
                } else {
                    paymentProfileType = 0;
                }

                if (paymentProfileType != targetType) {
                    continue;
                }

                String docNo = tp.getDocumentNumber();
                String refId = String.valueOf(tp.getId());

                // 1. Loại trừ chứng từ đã có trong dự báo
                if (ForecastDocumentFilterUtils.isExcluded(docNo, refId, criteria.getExcludedDocNos(), criteria.getExcludedRefIds())) {
                    continue;
                }

                // 1b. Chỉ lấy chứng từ hoạt động (status = 1), đã được phê duyệt (transactionStage = 3) và không bị hủy
                if (!CashflowCommonUtils.isApprovedTreasury(tp)) {
                    continue;
                }

                // 2. Tính chất: 1 - Thu (Inflow), 2 - Chi (Outflow)
                String itemNature = (tp.getTreasuryType() != null && tp.getTreasuryType() == 1) ? "inflow" : "outflow";

                if (StringUtils.hasText(criteria.getNature())) {
                    if (!criteria.getNature().trim().equalsIgnoreCase(itemNature)) {
                        continue;
                    }
                }

                // 2b. Lọc theo CashflowTypeId nếu chứng từ có chỉ định cashFlowTypeId
                if (criteria.getCashflowTypeId() != null && tp.getCashFlowTypeId() != null) {
                    if (!criteria.getCashflowTypeId().equals(tp.getCashFlowTypeId())) {
                        continue;
                    }
                }

                // 3. Ngày chứng từ và kiểm tra quá hạn
                Instant rawDate = tp.getDocDate() != null ? tp.getDocDate() : (tp.getPostingDate() != null ? tp.getPostingDate() : tp.getCreateDate());
                ForecastDocumentFilterUtils.DateEvaluationResult dateEval = ForecastDocumentFilterUtils.evaluateForecastDate(
                        rawDate, criteria.getFromDate(), criteria.getToDate(), criteria.isIncludeOverdue(), todayStart
                );
                if (dateEval == null) {
                    continue;
                }
                Instant pDate = dateEval.getEffectiveDate();
                boolean isOverdue = dateEval.isOverdue();

                // 4. Số tiền
                BigDecimal amount = tp.getLocalAmount() != null ? tp.getLocalAmount() : tp.getTransactionAmount();
                if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }

                String partnerName = tp.getReceiverName() != null ? tp.getReceiverName() : tp.getSenderName();

                // 5. Lọc từ khóa
                if (!ForecastDocumentFilterUtils.matchesKeyword(criteria.getKeyword(), docNo, tp.getDescription(), partnerName)) {
                    continue;
                }

                String src = (targetType == 1) ? "LENDING_SCHEDULE" : "LOAN_SCHEDULE";
                String method = (targetType == 1)
                        ? ForecastingMethod.LENDING_AMORTIZATION_SCHEDULE.name()
                        : ForecastingMethod.LOAN_AMORTIZATION_SCHEDULE.name();

                BigDecimal exchangeRate = null;
                if (tp.getTransactionAmount() != null && tp.getLocalAmount() != null
                        && tp.getTransactionAmount().compareTo(BigDecimal.ZERO) > 0) {
                    exchangeRate = tp.getLocalAmount().divide(tp.getTransactionAmount(), 4, RoundingMode.HALF_UP);
                }

                result.add(AvailableForecastDocumentDTO.builder()
                        .refDocumentId(refId)
                        .documentNo(docNo)
                        .source(src)
                        .nature(itemNature)
                        .forecastingMethod(method)
                        .partnerName(partnerName)
                        .forecastDate(pDate)
                        .amount(amount)
                        .description(tp.getDescription())
                        .overdue(isOverdue)
                        .currencyId(tp.getCurrencyId())
                        .exchangeRate(exchangeRate)
                        .originalAmount(tp.getTransactionAmount() != null ? tp.getTransactionAmount() : amount)
                        .build());
            }
        } catch (Exception ex) {
            log.warn("Fetch Treasury payments error: {}", ex.getMessage());
        }
    }
}
