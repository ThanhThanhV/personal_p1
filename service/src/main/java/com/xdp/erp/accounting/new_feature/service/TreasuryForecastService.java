package com.xdp.erp.accounting.new_feature.service;

import com.xdp.erp.accounting.new_feature.constant.SequenceCode;
import com.xdp.erp.accounting.new_feature.dto.CommonErrorLogDTO;
import com.xdp.erp.accounting.new_feature.dto.TreasuryForecastDTO;
import com.xdp.erp.accounting.new_feature.dto.TreasuryTransactionDTO;
import com.xdp.erp.accounting.new_feature.dto.filter.TreasuryForecastFilter;
import com.xdp.erp.accounting.new_feature.dto.request.TreasuryForecastRequest;
import com.xdp.erp.accounting.new_feature.dto.response.TreasuryForecastPeriodResponse;
import com.xdp.erp.accounting.new_feature.dto.response.TreasuryRepaymentScheduleGenerateResponse;
import com.xdp.erp.accounting.new_feature.model.*;
import com.xdp.erp.accounting.new_feature.repo.*;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.erp.AccountRefDTO;

import static com.xdp.erp.accounting.utils.ErrorUtil.errorMessage;

import com.xdp.md.sdk.dto.erp.PeriodDTO;
import com.xdp.md.sdk.dto.erp.TransCoaDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections.CollectionUtils;
import org.springframework.context.ApplicationContext;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;


import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
@Slf4j
public class TreasuryForecastService {

    private final SequenceService sequenceService;
    private final CommonErrorLogService commonErrorLogService;
    private final ErpMdModuleService erpMdModuleService;
    private final TreasuryTransactionService treasuryTransactionService;

    private final CommonErrorLogRepo commonErrorLogRepo;
    private final TreasuryProfileRepo treasuryProfileRepo;
    private final TreasuryInterestRepo treasuryInterestRepo;
    private final TreasuryForecastRepo treasuryForecastRepo;
    private final TreasuryTransactionRepo treasuryTransactionRepo;
    private final TreasuryTransactionDetailRepo treasuryTransactionDetailRepo;

    private final TreasuryCalculator calculator;
    private final ApplicationContext applicationContext;

    public Page<TreasuryForecastDTO> search(TreasuryForecastFilter filter, Pageable pageable) {
        filter.normalize();
        return treasuryForecastRepo.search(filter, filter.getCid(), pageable);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public List<TreasuryTransactionDTO> createTreasuryTransactions(Long cid, String uid, List<Long> forecastIds) {
        if (CollectionUtils.isEmpty(forecastIds)) {
            throw new BusinessException(Constants.ValidationCode.treasury_forecast_empty);
        }

        List<TreasuryTransactionDTO> result = new ArrayList<>();
        for (Long forecastId : forecastIds) {

            TreasuryForecast forecast = treasuryForecastRepo.findByIdForUpdate(forecastId)
                            .orElseThrow(() -> new BusinessException(Constants.ValidationCode.forecast_not_found));

            if (Constants.TREASURY_STATE.paid.v().equals(forecast.getState())) {
                throw new BusinessException(errorMessage("forecast-already-paid", forecastId));
            }

            List<TreasuryTransaction> exists = treasuryTransactionRepo.findByForecastIdAndCancelStatus(forecastId, Constants.CANCEL_STATUS_NORMAL);
            if (!exists.isEmpty()) {
                throw new BusinessException(errorMessage("transaction-already-exists-for-forecast", forecastId));
            }

            TreasuryProfile profile = treasuryProfileRepo
                    .findByIdAndStatus(forecast.getTreasuryProfileId(), Constants.STATUS_ACTIVE)
                    .orElseThrow(() -> new BusinessException(Constants.ValidationCode.treasury_profile_not_found));

            // refresh current period compound before create transaction
            updateDueForecast(profile.getId());

            if (!profile.getTreasuryProfileState().equals(Constants.WORKFLOW_STATUS.approved.v())) {
                throw new BusinessException(Constants.ValidationCode.treasury_profile_not_approved);
            }

            List<TreasuryTransactionDTO> transactions = createFromForecastAndProfile(cid, uid, forecast, profile);
            result.addAll(transactions);
            // Commit SUCCESS ở transaction riêng
            markSyncSuccess(cid, forecastId);
        }

        return result;
    }

    @Async
    public void processCreateMultiTransaction(Long cid, String uid, List<Long> forecastIds) {

        String logType = Constants.COMMON_ERR_TYPE.create_transaction_batch.v();

        if (CollectionUtils.isEmpty(forecastIds)) {
            return;
        }

        TreasuryForecastService self = applicationContext.getBean(TreasuryForecastService.class);
        List<Long> distinctForecastIds = forecastIds.stream().filter(Objects::nonNull).distinct().toList();

        if (distinctForecastIds.isEmpty()) {
            return;
        }

        List<Long> processingIds = self.markProcessing(cid, distinctForecastIds);

        if (processingIds.isEmpty()) {
            log.info("No forecast available for transaction sync, forecastIds={}", distinctForecastIds);
            return;
        }

        log.info("Start create treasury transactions, processingIds={}", processingIds);

        for (Long forecastId : forecastIds) {
            try {
                // Xử lý từng forecast độc lập
                self.createTreasuryTransactions(cid, uid, List.of(forecastId));
                commonErrorLogService.afterSuccess(cid, forecastId, logType);
                log.info("Create treasury transaction success, forecastId={}", forecastId);
            } catch (Exception e) {
                log.error("Create treasury transaction failed, forecastId={}", forecastId, e);
                // create new err
                commonErrorLogService.createLog(cid, uid, logType, forecastId, e);
                self.markPending(cid, forecastId);
            }
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public List<Long> markProcessing(Long cid, List<Long> forecastIds) {
        if (CollectionUtils.isEmpty(forecastIds)) {
            return Collections.emptyList();
        }
        return treasuryForecastRepo.claimForTransactionSync(cid, forecastIds);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markSyncSuccess(Long cid, Long forecastId) {
        treasuryForecastRepo.updateTransactionSyncStatus(cid, forecastId, Constants.SYNC_TRANSACTION_STATE.success.v());
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markPending(Long cid, Long forecastId) {
        treasuryForecastRepo.updateTransactionSyncStatus(cid, forecastId, Constants.SYNC_TRANSACTION_STATE.pending.v());
    }

    public CommonErrorLogDTO getErrLogByForecastId(Long cid, Long forecastId) {
        String logType = Constants.COMMON_ERR_TYPE.create_transaction_batch.v();
        return commonErrorLogService.getErrLogByForecastId(cid, forecastId, logType);
    }

    @Transactional
    public TreasuryRepaymentScheduleGenerateResponse generate(Long cid, String uid, Long treasuryProfileId) {
        // Kiểm tra forecast đã tồn tại hay chưa
        // Hàm generate chỉ được dùng để tạo lịch lần đầu
        List<TreasuryForecast> oldForecast = treasuryForecastRepo
                .findByTreasuryProfileIdOrderByPaymentDateAsc(treasuryProfileId);
        if (!CollectionUtils.isEmpty(oldForecast)) {
            throw new BusinessException(Constants.ValidationCode.treasury_profile_forecast_already_exists);
        }
        // Lấy hồ sơ vay
        TreasuryProfile profile = treasuryProfileRepo.findByIdAndStatus(treasuryProfileId, Constants.STATUS_ACTIVE)
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.treasury_profile_not_found));
        // Lấy toàn bộ cấu hình lãi suất đang active,
        // sắp xếp theo ngày hiệu lực tăng dần để calculator xử lý các đoạn lãi suất.
        List<TreasuryInterest> interests = treasuryInterestRepo
                .findByTreasuryProfileIdAndStateOrderByEffectiveDateAsc(treasuryProfileId, "ACTIVE");
        // Không có cấu hình lãi suất thì không thể generate forecast.
        if (CollectionUtils.isEmpty(interests)) {
            throw new BusinessException(Constants.ValidationCode.interest_config_not_found);
        }
        // Generate toàn bộ ngày trả gốc.
        List<Instant> principalDates = generatePrincipalDates(profile);
        // Generate toàn bộ ngày trả lãi.
        List<Instant> interestDates = generateInterestDates(profile);
        // Merge ngày trả gốc và ngày trả lãi thành một timeline duy nhất.
        // Nếu cùng một ngày vừa trả gốc vừa trả lãi thì chỉ tạo một forecast row.
        SortedSet<Instant> paymentDates = new TreeSet<>();
        paymentDates.addAll(principalDates);
        paymentDates.addAll(interestDates);

        List<TreasuryForecast> forecasts = new ArrayList<>();

        // Lần generate đầu tiên chỉ tính trên số tiền ĐÃ GIẢI NGÂN thực tế.
        BigDecimal remainingPrincipal = profile.getTotalDisbursedAmountFcy();
        // Tổng lãi của các forecast được generate.
        BigDecimal totalInterest = BigDecimal.ZERO;
        // Tổng tiền phải trả của các forecast được generate.
        BigDecimal totalPayment = BigDecimal.ZERO;
        // Mốc bắt đầu của từng row forecast.
        Instant rowPeriodFrom = profile.getDisbursementDate();
        // Mốc bắt đầu tính lãi.
        // Chỉ reset khi thực sự có ngày trả lãi.
        Instant interestAccrualFrom = profile.getDisbursementDate();

        int installmentNo = 1;
        // Duyệt toàn bộ timeline trả nợ.
        for (Instant paymentDate : paymentDates) {
            // Mốc kết thúc của row hiện tại.
            Instant rowPeriodTo = paymentDate;
            // Có phải kỳ trả gốc không
            boolean isPrincipalPayment = calculator.containsDate(principalDates, paymentDate);
            // Có phải kỳ trả lãi không
            boolean isInterestPayment = calculator.containsDate(interestDates, paymentDate);
            // Nếu là ngày trả gốc thì chia đều dư nợ còn lại cho số kỳ trả gốc còn lại.
            BigDecimal principalDue = isPrincipalPayment
                            ? calculator.calculatePrincipalDue(
                            profile,
                            paymentDate,
                            principalDates,
                            remainingPrincipal)
                            : BigDecimal.ZERO;

            // Trả lãi
            BigDecimal interestDue = BigDecimal.ZERO;
            // Số ngày tính lãi của kỳ.
            int interestDays = 0;
            // Chi tiết cách tính lãi.
            String interestCalculationDetail = null;
            // Chỉ tính lãi khi paymentDate là ngày trả lãi.
            if (isInterestPayment) {
                // Kỳ tính lãi bắt đầu từ lần trả lãi trước.
                Instant accrualFrom = interestAccrualFrom;
                // Kỳ tính lãi kết thúc tại ngày trả lãi hiện tại.
                Instant accrualTo = paymentDate;
                // Tính số ngày của kỳ lãi.
                interestDays = (int) ChronoUnit.DAYS.between(interestAccrualFrom, paymentDate);

                // Tính lãi
                interestDue = calculator.calculateInterestDue(
                        profile,
                        accrualFrom,
                        accrualTo,
                        interests,
                        principalDates,
                        remainingPrincipal,
                        profile.getBaseDays()
                );

                // Lưu lại thông tin cấu hình lãi suất đã áp dụng.
                interestCalculationDetail = calculator.buildInterestCalculationDetail(
                                profile,
                                accrualFrom,
                                accrualTo,
                                interests,
                                principalDates,
                                remainingPrincipal,
                                profile.getBaseDays()
                        );
                // Đã thu lãi tại paymentDate nên kỳ tính lãi tiếp theo sẽ bắt đầu từ ngày này.
                interestAccrualFrom = paymentDate;
            }
            // Tổng số tiền phải trả của forecast.
            BigDecimal totalDue = principalDue.add(interestDue);

            // Build forecast row
            TreasuryForecast forecast = TreasuryForecast.builder()
                            .treasuryProfileId(profile.getId())
                            .installmentNo(installmentNo++)
                            .periodFrom(rowPeriodFrom)
                            .periodTo(rowPeriodTo)
                            .effectiveDate(rowPeriodFrom)
                            .paymentDate(paymentDate)
                            .interestCalculationDetail(interestCalculationDetail)
                            .openingPrincipalBalance(round(remainingPrincipal))
                            .interestDays(interestDays)
                            .principalDue(round(principalDue))
                            .interestDue(round(interestDue))
                            .totalDue(round(totalDue))
                            .paidAmount(BigDecimal.ZERO)
                            .feeDue(BigDecimal.ZERO)
                            .remainingAmount(round(totalDue))
                            .state(Constants.TREASURY_STATE.pending.v())
                            .syncTransactionState(Constants.SYNC_TRANSACTION_STATE.pending.v())
                            .companyId(cid)
                            .createBy(uid)
                            .createDate(Instant.now())
                            .build();

            forecasts.add(forecast);

            // Sau khi tính lãi và tạo forecast mới giảm dư nợ bằng phần gốc phải trả của kỳ này.
            remainingPrincipal = remainingPrincipal.subtract(round(principalDue));
            // Cộng tổng lãi.
            totalInterest = totalInterest.add(round(interestDue));
            // Cộng tổng tiền phải trả.
            totalPayment = totalPayment.add(round(totalDue));
            // Row tiếp theo bắt đầu từ paymentDate hiện tại.
            rowPeriodFrom = rowPeriodTo;
        }
        // Lưu toàn bộ forecast.
        forecasts = treasuryForecastRepo.saveAll(forecasts);
        // Cập nhật tổng lãi dự kiến vào profile.
        updateProfile(profile, totalInterest);
        // Update lại kỳ hiện tại.
        // Đặc biệt cần thiết cho COMPOUND vì kỳ hiện tại có thể nhận carry interest từ các kỳ trước chưa thanh toán.
        updateDueForecast(treasuryProfileId);

        return TreasuryRepaymentScheduleGenerateResponse
                .builder()
                .treasuryProfileId(profile.getId())
                .generatedSchedules(forecasts.size())
                .totalPrincipal(profile.getTotalDisbursedAmountFcy())
                .totalInterest(totalInterest)
                .totalPayment(totalPayment)
                .regenerated(false)
                .build();
    }

    @Transactional
    public TreasuryRepaymentScheduleGenerateResponse reGenerate(Long cid, String uid, Long treasuryProfileId) {
        // Lấy hồ sơ vay đang active.
        TreasuryProfile profile = treasuryProfileRepo.findByIdAndStatus(treasuryProfileId, Constants.ENTITY_ACTIVE)
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.treasury_profile_not_found));
        // Lấy toàn bộ cấu hình lãi suất đang active, sắp xếp theo ngày hiệu lực tăng dần.
        List<TreasuryInterest> interests = treasuryInterestRepo
                        .findByTreasuryProfileIdAndStateOrderByEffectiveDateAsc(treasuryProfileId, "ACTIVE");
        // Không có cấu hình lãi suất thì không thể regenerate forecast.
        if (CollectionUtils.isEmpty(interests)) {
            throw new BusinessException(Constants.ValidationCode.interest_config_not_found);
        }
        // Lấy toàn bộ forecast hiện tại của profile.
        List<TreasuryForecast> existingForecasts = treasuryForecastRepo
                        .findByTreasuryProfileIdOrderByPaymentDateAsc(treasuryProfileId);
        // Chưa từng generate forecast thì không được regenerate.
        if (CollectionUtils.isEmpty(existingForecasts)) {
            throw new BusinessException(Constants.ValidationCode.forecast_not_found);
        }

        // Forecast PAID/PARTIAL đã phát sinh thanh toán hoặc đã được xử lý thì không được regenerate lại.
        List<TreasuryForecast> paidForecasts = existingForecasts.stream()
                .filter(f -> Constants.TREASURY_STATE.paid.v().equals(f.getState())
                        || Constants.TREASURY_STATE.partial.v().equals(f.getState()))
                .toList();
        // Lấy các forecast đang PENDING.
        List<TreasuryForecast> pendingForecasts = existingForecasts.stream()
                .filter(f -> Constants.TREASURY_STATE.pending.v().equals(f.getState()))
                .toList();
        // Nếu không còn forecast PENDING thì không còn gì để regenerate.
        if (CollectionUtils.isEmpty(pendingForecasts)) {
            return TreasuryRepaymentScheduleGenerateResponse
                    .builder()
                    .treasuryProfileId(profile.getId())
                    .generatedSchedules(0)
                    .totalPrincipal(profile.getTotalDisbursedAmountFcy())
                    .totalInterest(BigDecimal.ZERO)
                    .totalPayment(BigDecimal.ZERO)
                    .regenerated(true)
                    .build();
        }
        // Lấy ID của các forecast PENDING.
        List<Long> pendingForecastIds = pendingForecasts.stream().map(TreasuryForecast::getId).toList();
        // Lấy các transaction đã được tạo cho những forecast PENDING.
        List<TreasuryTransaction> transactions = treasuryTransactionRepo.findByCompanyIdAndForecastIdIn(
                        cid,
                        pendingForecastIds
                );
        // Group transaction theo forecastId để kiểm tra từng forecast.
        Map<Long, List<TreasuryTransaction>> transactionMap = transactions.stream()
                        .filter(t -> t.getForecastId() != null)
                        .collect(Collectors.groupingBy(TreasuryTransaction::getForecastId));

        // Forecast PENDING nhưng đã có transaction APPROVED được xem là đã CAM KẾT trả và không được regenerate.
        List<TreasuryForecast> protectedForecasts = pendingForecasts.stream()
                .filter(forecast -> transactionMap.getOrDefault(forecast.getId(), Collections.emptyList())
                        .stream()
                        .anyMatch(t -> Objects.equals(t.getTreasuryTransactionState(),
                                        Constants.WORKFLOW_STATUS.approved.v()))
                ).toList();
        // Lưu ID của các forecast đã được bảo vệ.
        Set<Long> protectedForecastIds = protectedForecasts.stream()
                .map(TreasuryForecast::getId)
                .collect(Collectors.toSet());
        // Chỉ những forecast PENDING chưa có transaction APPROVED mới được phép xóa và generate lại.
        List<TreasuryForecast> forecastsToRegenerate = pendingForecasts.stream()
                .filter(forecast -> !protectedForecastIds.contains(forecast.getId()))
                .toList();
        // Lấy toàn bộ transaction thuộc những forecast sẽ bị regenerate.
        List<TreasuryTransaction> transactionsToDelete = forecastsToRegenerate.stream()
                .flatMap(forecast -> transactionMap
                        .getOrDefault(
                                forecast.getId(),
                                Collections.emptyList()
                        )
                        .stream())
                .toList();
        // Xóa transaction cũ của các forecast sẽ generate lại.
        if (!transactionsToDelete.isEmpty()) {
            treasuryTransactionRepo.deleteAll(transactionsToDelete);
        }
        // Xóa các forecast PENDING chưa có transaction APPROVED.
        deletePendingForecast(forecastsToRegenerate);
        // Generate lại toàn bộ ngày trả gốc.
        List<Instant> principalDates = generatePrincipalDates(profile);
        // Generate lại toàn bộ ngày trả lãi.
        List<Instant> interestDates = generateInterestDates(profile);
        // Merge ngày trả gốc và ngày trả lãi thành một timeline.
        SortedSet<Instant> paymentDates = new TreeSet<>();
        paymentDates.addAll(principalDates);
        paymentDates.addAll(interestDates);
        /*
         * Forecast cuối cùng đã được giữ nguyên.
         * Bao gồm: PAID, PARTIAL, PENDING nhưng transaction đã APPROVED
         * Forecast này là mốc để bắt đầu generate phần tương lai.
         */
        TreasuryForecast lastProtectedForecast = Stream.concat(paidForecasts.stream(), protectedForecasts
                        .stream())
                        .max(Comparator.comparing(TreasuryForecast::getPaymentDate))
                        .orElse(null);

        /*
         * Xác định thời điểm bắt đầu generate lại.
         * Nếu đã có forecast được bảo vệ: -> bắt đầu từ periodTo của forecast cuối cùng.
         * Nếu chưa có forecast được bảo vệ: -> bắt đầu từ forecast pending đầu tiên.
         */
        Instant regeneratePeriodFrom = lastProtectedForecast != null
                        ? lastProtectedForecast.getPeriodTo()
                        : pendingForecasts.getFirst().getPeriodFrom();
        // Xác định payment date cuối cùng đã được giữ nguyên.
        Instant regeneratePaymentFrom = lastProtectedForecast != null
                        ? lastProtectedForecast.getPaymentDate()
                        : pendingForecasts.getFirst().getPaymentDate();
        /*
         * Chỉ lấy những payment date chưa được bảo vệ.
         * Nếu có forecast protected: -> chỉ lấy ngày SAU paymentDate cuối cùng.
         * Nếu chưa có protected forecast: -> lấy từ paymentDate của pending forecast đầu tiên.
         */
        List<Instant> futurePaymentDates = paymentDates.stream()
                .filter(d -> lastProtectedForecast == null
                        ? !d.isBefore(regeneratePaymentFrom)
                        : d.isAfter(regeneratePaymentFrom))
                .toList();
        // Số thứ tự installment tiếp tục từ forecast cuối cùng đã được bảo vệ.
        int installmentNo = lastProtectedForecast == null
                ? pendingForecasts.getFirst().getInstallmentNo()
                : lastProtectedForecast.getInstallmentNo() + 1;
        /*
         * Tính tổng gốc đã được "cam kết".
         * Bao gồm:
         * - PAID
         * - PARTIAL
         * - PENDING + transaction APPROVED
         * Không chỉ tính PAID/PARTIAL vì APPROVED transaction cũng đã xác định số gốc của forecast
         */
        BigDecimal deductedPrincipal = Stream.concat(
                        paidForecasts.stream(),
                        protectedForecasts.stream()
                )
                .map(TreasuryForecast::getPrincipalDue)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        //  Dư nợ gốc còn lại để generate các forecast tương lai.
        BigDecimal remainingPrincipal = Optional.ofNullable(profile.getTotalDisbursedAmountFcy())
                .orElse(BigDecimal.ZERO)
                .subtract(deductedPrincipal)
                .max(BigDecimal.ZERO);
        // Lấy các payment date tương lai có trả gốc.
        List<Instant> remainingPrincipalDates = futurePaymentDates.stream()
                .filter(date -> calculator.containsDate(principalDates, date))
                .toList();

         // Chia đều dư nợ còn lại cho các kỳ trả gốc tương lai.
         // Kỳ cuối sẽ được xử lý riêng để nhận toàn bộ phần dư do rounding.
        BigDecimal principalPerInstallment = remainingPrincipalDates.isEmpty()
                ? BigDecimal.ZERO
                : remainingPrincipal.divide(
                BigDecimal.valueOf(remainingPrincipalDates.size()),
                2,
                RoundingMode.HALF_UP
        );
        // Tổng lãi của các forecast mới.
        BigDecimal totalInterest = BigDecimal.ZERO;
        // Tổng tiền phải trả của các forecast mới.
        BigDecimal totalPayment = BigDecimal.ZERO;
        // Mốc bắt đầu của row forecast đầu tiên.
        Instant rowPeriodFrom = regeneratePeriodFrom;
        /*
         * Mốc bắt đầu tính lãi.
         * Bắt đầu từ periodFrom của forecast đầu tiên được generate lại,
         * KHÔNG bắt đầu lại từ ngày giải ngân ban đầu.
         */
        Instant interestAccrualFrom = regeneratePeriodFrom;

        List<TreasuryForecast> forecasts = new ArrayList<>();

        // Generate từng payment date tương lai.
        for (Instant paymentDate : futurePaymentDates) {
            // Mốc kết thúc của row hiện tại.
            Instant rowPeriodTo = paymentDate;
            // Kiểm tra có trả gốc tại ngày này không.
            boolean isPrincipalPayment = calculator.containsDate(principalDates, paymentDate);
            // Kiểm tra có trả lãi tại ngày này không.
            boolean isInterestPayment = calculator.containsDate(interestDates, paymentDate);
            // Principal due
            BigDecimal principalDue = BigDecimal.ZERO;
            // Nếu là ngày trả gốc thì tính số gốc phải trả.
            if (isPrincipalPayment) {
                // Nếu là kỳ gốc cuối cùng thì trả toàn bộ phần còn lại.
                if (paymentDate.equals(remainingPrincipalDates.getLast())) {
                    principalDue = remainingPrincipal;
                } else {
                    // Các kỳ trước chia đều dư nợ còn lại.
                    principalDue = principalPerInstallment;
                }
            }
            // Interest due
            BigDecimal interestDue = BigDecimal.ZERO;
            // Số ngày tính lãi.
            int interestDays = 0;
            // Chi tiết cách tính lãi.
            String interestCalculationDetail = null;
            // Chỉ tính lãi tại ngày thực sự thu lãi.
            if (isInterestPayment) {
                // Bắt đầu tính lãi từ lần thu lãi trước.
                Instant accrualFrom = interestAccrualFrom;
                // Kết thúc tính lãi tại ngày hiện tại.
                Instant accrualTo = paymentDate;
                // Tính số ngày của kỳ lãi.
                interestDays = (int) ChronoUnit.DAYS.between(
                        accrualFrom,
                        accrualTo);
                /*
                 * Tính lãi trên opening principal của kỳ.
                 * Lưu ý:
                 * - Không dùng calculateOpeningPrincipal().
                 * - remainingPrincipal chính là dư nợ đầu kỳ mà caller đã xác định.
                 * - Nếu ngày này vừa trả lãi vừa trả gốc thì lãi vẫn tính trên
                 *   dư nợ trước khi giảm principalDue.
                 */
                interestDue = calculator.calculateInterestDue(
                        profile,
                        accrualFrom,
                        accrualTo,
                        interests,
                        principalDates,
                        remainingPrincipal,
                        profile.getBaseDays());
                // Lưu chi tiết cách tính lãi.
                interestCalculationDetail =
                        calculator.buildInterestCalculationDetail(
                                profile,
                                accrualFrom,
                                accrualTo,
                                interests,
                                principalDates,
                                remainingPrincipal,
                                profile.getBaseDays()
                        );

                // Sau khi thu lãi, kỳ tính lãi tiếp theo bắt đầu từ paymentDate.
                interestAccrualFrom = paymentDate;
            }
            // Tổng tiền phải trả của forecast.
            BigDecimal totalDue = principalDue.add(interestDue);
            // Tạo forecast mới.
            TreasuryForecast forecast = TreasuryForecast.builder()
                            .treasuryProfileId(profile.getId())
                            .installmentNo(installmentNo++)
                            .periodFrom(rowPeriodFrom)
                            .periodTo(rowPeriodTo)
                            .effectiveDate(rowPeriodFrom)
                            .paymentDate(paymentDate)
                            .openingPrincipalBalance(remainingPrincipal)
                            .interestCalculationDetail(interestCalculationDetail)
                            .interestDays(interestDays)
                            .principalDue(round(principalDue))
                            .interestDue(round(interestDue))
                            .totalDue(round(totalDue))
                            .paidAmount(BigDecimal.ZERO)
                            .feeDue(BigDecimal.ZERO)
                            .remainingAmount(round(totalDue))
                            .state(Constants.TREASURY_STATE.pending.v())
                            .syncTransactionState(Constants.SYNC_TRANSACTION_STATE.pending.v())
                            .companyId(cid)
                            .createBy(uid)
                            .createDate(Instant.now())
                            .build();

            forecasts.add(forecast);

            // Sau khi tính lãi và tạo forecast mới giảm dư nợ bằng phần gốc của kỳ hiện tại.
            remainingPrincipal = remainingPrincipal.subtract(round(principalDue));
            // Cộng tổng lãi của forecast mới.
            totalInterest = totalInterest.add(round(interestDue));
            // Cộng tổng tiền phải trả của forecast mới.
            totalPayment = totalPayment.add(round(totalDue));
            // Row tiếp theo bắt đầu từ paymentDate hiện tại.
            rowPeriodFrom = rowPeriodTo;
        }
        // Lưu các forecast mới.
        treasuryForecastRepo.saveAll(forecasts);
        //Tính tổng lãi của toàn bộ forecast sau regenerate.
        BigDecimal totalPaid = paidForecasts.stream()
                .map(TreasuryForecast::getInterestDue)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        // Tổng lãi dự kiến của toàn bộ lịch sau regenerate.
        BigDecimal totalInterestDueAfter = totalPaid.add(totalInterest);
        // Cập nhật tổng lãi vào profile.
        updateProfile(profile, totalInterestDueAfter);
        // update compound current period
        updateDueForecast(treasuryProfileId);
        return TreasuryRepaymentScheduleGenerateResponse
                .builder()
                .treasuryProfileId(profile.getId())
                .generatedSchedules(forecasts.size())
                .totalPrincipal(profile.getTotalDisbursedAmountFcy())
                .totalInterest(totalInterest)
                .totalPayment(totalPayment)
                .regenerated(true)
                .build();
    }

    @Transactional
    public void recalculatePaidInterestForecasts(
            Long cid,
            String uid,
            Long treasuryProfileId,
            Instant earliestEffectiveDate) {

        // Lấy hồ sơ vay đang active.
        TreasuryProfile profile = treasuryProfileRepo.findByIdAndStatus(treasuryProfileId, Constants.ENTITY_ACTIVE)
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.treasury_profile_not_found));

        // Lấy cấu hình lãi suất ACTIVE.
        List<TreasuryInterest> interests = treasuryInterestRepo.findByTreasuryProfileIdAndStateOrderByEffectiveDateAsc(
                        treasuryProfileId, "ACTIVE");

        if (CollectionUtils.isEmpty(interests)) {
            throw new BusinessException(Constants.ValidationCode.interest_config_not_found);
        }

        // Lấy forecast hiện tại.
        List<TreasuryForecast> forecasts = treasuryForecastRepo
                .findByTreasuryProfileIdOrderByPaymentDateAsc(treasuryProfileId);

        if (CollectionUtils.isEmpty(forecasts)) {
            throw new BusinessException(Constants.ValidationCode.forecast_not_found);
        }

        // Chỉ lấy các kỳ có khoảng tính lãi bị ảnh hưởng bởi lãi suất mới.
        List<TreasuryForecast> affectedForecasts = forecasts.stream()
                .filter(f -> f.getPeriodFrom() != null && f.getPeriodTo() != null)
                .filter(f -> f.getPeriodTo().isAfter(earliestEffectiveDate))
                .toList();

        if (affectedForecasts.isEmpty()) {
            return;
        }

        List<Instant> principalDates = generatePrincipalDates(profile);

        for (TreasuryForecast forecast : affectedForecasts) {

            BigDecimal openingPrincipal = Optional
                    .ofNullable(forecast.getOpeningPrincipalBalance())
                    .orElse(BigDecimal.ZERO);

            BigDecimal interestDue = calculator.calculateInterestDue(
                    profile,
                    forecast.getPeriodFrom(),
                    forecast.getPeriodTo(),
                    interests,
                    principalDates,
                    openingPrincipal,
                    profile.getBaseDays()
            );

            String detail = calculator.buildInterestCalculationDetail(
                    profile,
                    forecast.getPeriodFrom(),
                    forecast.getPeriodTo(),
                    interests,
                    principalDates,
                    openingPrincipal,
                    profile.getBaseDays()
            );

            interestDue = round(interestDue);
            BigDecimal principalDue = Optional.ofNullable(forecast.getPrincipalDue()).orElse(BigDecimal.ZERO);
            BigDecimal feeDue = Optional.ofNullable(forecast.getFeeDue()).orElse(BigDecimal.ZERO);
            BigDecimal paidAmount = Optional.ofNullable(forecast.getPaidAmount()).orElse(BigDecimal.ZERO);
            BigDecimal totalDue = round(principalDue.add(interestDue).add(feeDue));

            // Chỉ cập nhật giá trị tiền lãi và các giá trị tổng hợp.
            forecast.setInterestDue(interestDue);
            forecast.setInterestCalculationDetail(detail);
            forecast.setTotalDue(totalDue);
            forecast.setRemainingAmount(round(totalDue.subtract(paidAmount)));
        }

        treasuryForecastRepo.saveAll(affectedForecasts);

        // Cập nhật tổng lãi theo toàn bộ forecast sau khi tính lại.
        BigDecimal totalInterest = forecasts.stream()
                .map(TreasuryForecast::getInterestDue)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        updateProfile(profile, round(totalInterest));
    }

    public void updateDueForecast(Long treasuryProfileId) {

        Instant now = Instant.now();

        TreasuryForecast currentForecast = treasuryForecastRepo
                .findFirstByTreasuryProfileIdAndPeriodFromLessThanEqualAndPeriodToGreaterThanOrderByPeriodFromAsc(
                        treasuryProfileId, now, now)
                .orElseThrow(() -> new BusinessException("current-forecast-not-found"));

        // tính toàn bộ lãi được carry từ các kỳ trước
        BigDecimal carryInterest = calculateCarryInterest(treasuryProfileId, currentForecast.getPeriodFrom());

        // Tính lãi kỳ hiện tại
        BigDecimal interestDue = calculateCurrentInterest(currentForecast, treasuryProfileId, carryInterest);

        updateForecastAmount(currentForecast, interestDue);

        treasuryForecastRepo.save(currentForecast);
    }

    public List<TreasuryForecastDTO> getByProfileIds(Long cid, String uid,
                                                     TreasuryForecastRequest request) {
        // normalized states
        if (request.getStates() == null || request.getStates().isEmpty()) {
            request.setStates(List.of(Constants.TREASURY_STATE.pending.v(),
                    Constants.TREASURY_STATE.paid.v(),
                    Constants.TREASURY_STATE.overdue.v(),
                    Constants.TREASURY_STATE.partial.v()));
        }

        return treasuryForecastRepo.getByTreasuryProfile(cid, request.getProfileIds(), request.getStates());
    }


    public List<TreasuryForecastPeriodResponse> getPeriodByProfileIds(Long cid, String uid,
                                                                      TreasuryForecastRequest request) {
        // normalized states
        if (request.getStates() == null || request.getStates().isEmpty()) {
            request.setStates(List.of(Constants.TREASURY_STATE.pending.v(),
                    Constants.TREASURY_STATE.paid.v(),
                    Constants.TREASURY_STATE.overdue.v(),
                    Constants.TREASURY_STATE.cancelled.v(),
                    Constants.TREASURY_STATE.partial.v()));
        }
        List<TreasuryForecast> forecasts = treasuryForecastRepo
                .findByStatusAndCompanyIdAndTreasuryProfileIdInAndStateInOrderByPeriodFromAsc(
                        Constants.ENTITY_ACTIVE,
                        cid,
                        request.getProfileIds(),
                        request.getStates()
                );
        if (forecasts.isEmpty()) {
            return Collections.emptyList();
        }

        Map<Long, AtomicInteger> periodCounter = new HashMap<>();

        forecasts.sort(Comparator.comparing(TreasuryForecast::getTreasuryProfileId)
                        .thenComparing(TreasuryForecast::getPeriodFrom));

        return forecasts.stream()
                .map(item -> {
                    int periodNo = periodCounter
                            .computeIfAbsent(item.getTreasuryProfileId(), k -> new AtomicInteger(0))
                            .incrementAndGet();

                    return TreasuryForecastPeriodResponse.builder()
                            .refForecastId(item.getId())
                            .periodFrom(item.getPeriodFrom())
                            .periodTo(item.getPeriodTo())
                            .periodName(String.format("Kỳ %d", periodNo))
                            .build();
                }).toList();
    }

    private void updateProfile(TreasuryProfile profile, BigDecimal totalInterest) {
        profile.setTotalInterestLcy(totalInterest.multiply(profile.getExchangeRate()));
        profile.setTotalInterestFcy(totalInterest);
        treasuryProfileRepo.save(profile);
    }

    private void deletePendingForecast(List<TreasuryForecast> forecasts) {
        if (forecasts == null || forecasts.isEmpty()) {
            return;
        }

        List<Long> forecastIds = forecasts.stream()
                .map(TreasuryForecast::getId)
                .toList();

        // Delete transaction pending
        treasuryTransactionRepo.deleteByForecastIdIn(forecastIds);
        treasuryForecastRepo.deleteAll(forecasts);
    }

    private Instant addCycle(Instant instant, Integer cycle, String unit) {
        if (cycle == null || cycle <= 0) {
            throw new BusinessException(Constants.ValidationCode.invalid_repayment_cycle);
        }

        ZoneId zoneId = ZoneId.systemDefault();
        LocalDateTime dateTime = LocalDateTime.ofInstant(instant, zoneId);

        return switch (unit.trim().toUpperCase()) {
            case "MONTH" -> dateTime.plusMonths(cycle)
                    .atZone(zoneId)
                    .toInstant();

            case "YEAR" -> dateTime.plusYears(cycle)
                    .atZone(zoneId)
                    .toInstant();

            default -> throw new BusinessException(Constants.ValidationCode.unsupported_repayment_cycle);
        };
    }

    private List<Instant> generatePrincipalDates(TreasuryProfile profile) {

        List<Instant> dates = new ArrayList<>();

        Instant current = normalizeDate(profile.getFirstPrincipalPaymentDate());

        Instant maturityDate = normalizeDate(calculateMaturityDate(
                profile.getDisbursementDate(),
                profile.getTerm(),
                profile.getTermUnit()
        ));

        while (!current.isAfter(maturityDate)) {
            dates.add(current);

            Instant next = normalizeDate(
                    addCycle(
                            current,
                            profile.getPrincipalRepaymentCycle(),
                            profile.getPrincipalRepaymentUnit()
                    )
            );

            // Nếu kỳ tiếp theo vượt ngày đáo hạn thì thêm ngày đáo hạn làm kỳ cuối
            if (next.isAfter(maturityDate)) {
                if (!current.equals(maturityDate)) {
                    dates.add(maturityDate);
                }
                break;
            }

            current = next;
        }

        return dates;
    }

    private List<Instant> generateInterestDates(TreasuryProfile profile) {

        List<Instant> dates = new ArrayList<>();

        Instant current = normalizeDate(profile.getFirstInterestPaymentDate());

        Instant maturityDate = normalizeDate(calculateMaturityDate(
                profile.getDisbursementDate(),
                profile.getTerm(),
                profile.getTermUnit()
        ));

        while (!current.isAfter(maturityDate)) {
            dates.add(current);

            Instant next = normalizeDate(
                    addCycle(
                            current,
                            profile.getInterestRepaymentCycle(),
                            profile.getInterestRepaymentUnit()
                    )
            );

            // Kỳ tiếp theo vượt ngày đáo hạn => ngày đáo hạn là kỳ cuối
            if (next.isAfter(maturityDate)) {
                if (!current.equals(maturityDate)) {
                    dates.add(maturityDate);
                }
                break;
            }

            current = next;
        }

        return dates;
    }

    private Instant normalizeDate(Instant instant) {
        return instant.atZone(ZoneId.systemDefault())
                .toLocalDate()
                .atStartOfDay(ZoneId.systemDefault())
                .toInstant();
    }

    private Instant calculateMaturityDate(Instant disbursementDate, Integer term, String termUnit) {
        ZoneId zoneId = ZoneId.systemDefault();
        LocalDate localDate = disbursementDate.atZone(zoneId).toLocalDate();
        LocalDate maturityDate = switch (termUnit) {
            case "DAY" -> localDate.plusDays(term);
            case "MONTH" -> localDate.plusMonths(term);
            case "YEAR" -> localDate.plusYears(term);
            default -> throw new BusinessException(Constants.ValidationCode.unsupported_term_unit);
        };

        return maturityDate.atStartOfDay(zoneId).toInstant();
    }

    private List<TreasuryTransactionDTO> createFromForecastAndProfile(
            Long cid,
            String uid,
            TreasuryForecast forecast,
            TreasuryProfile profile
    ) {
        if (profile.getTreasuryType() == null) {
            throw new BusinessException(Constants.ValidationCode.invalid_treasury_type_of_profile);
        }

        List<TreasuryTransactionDTO> result = new ArrayList<>();

        // Create transaction header
        TreasuryTransaction principal = createTransactionByType(cid, uid, forecast, profile, Constants.TREASURY_TRANSACTION_TYPE.principal.v());
        TreasuryTransaction interest = createTransactionByType(cid, uid, forecast, profile, Constants.TREASURY_TRANSACTION_TYPE.interest.v());

        boolean hasPrincipal = principal.getTotalDue() != null && principal.getTotalDue().compareTo(BigDecimal.ZERO) > 0;
        boolean hasInterest = interest.getTotalDue() != null && interest.getTotalDue().compareTo(BigDecimal.ZERO) > 0;

        // Save transaction header
        if (hasPrincipal) {
            principal = treasuryTransactionRepo.save(principal);
        }

        if (hasInterest) {
            interest = treasuryTransactionRepo.save(interest);
        }

        // Create transaction detail
        if (hasPrincipal) {
            List<TreasuryTransactionDetail> principalDetails = createTreasuryDetail(principal);
            principalDetails = treasuryTransactionDetailRepo.saveAll(principalDetails);
            TreasuryTransactionDTO principalDTO = TreasuryTransaction.toDTO(principal);
            principalDTO.setTreasuryTransactionDetailDTOS(TreasuryTransactionDetail.toListDTO(principalDetails));
            result.add(principalDTO);
        }

        if (hasInterest) {
            List<TreasuryTransactionDetail> interestDetails = createTreasuryDetail(interest);
            interestDetails = treasuryTransactionDetailRepo.saveAll(interestDetails);
            TreasuryTransactionDTO interestDTO = TreasuryTransaction.toDTO(interest);
            interestDTO.setTreasuryTransactionDetailDTOS(TreasuryTransactionDetail.toListDTO(interestDetails));
            result.add(interestDTO);
        }

        return result;
    }

    private List<TreasuryTransactionDetail> createTreasuryDetail(TreasuryTransaction header) {
        TreasuryProfile profile = treasuryProfileRepo.findByIdAndStatus(
                        header.getTreasuryProfileId(),
                        Constants.STATUS_ACTIVE
                ).orElseThrow(() -> new BusinessException(Constants.ValidationCode.profile_not_found));

        List<TransCoaDTO> transCoaDTOS = erpMdModuleService.getTransCoaById(
                profile.getCompanyId(),
                profile.getCreateBy(),
                header.getTransactionTypeId()
        );

        if (CollectionUtils.isEmpty(transCoaDTOS)) {
            throw new BusinessException(Constants.ValidationCode.transaction_coa_not_found);
        }

        List<AccountRefDTO> items = transCoaDTOS.getFirst().getItems();

        if (CollectionUtils.isEmpty(items)) {
            throw new BusinessException(Constants.ValidationCode.account_references_not_found);
        }

        int index = Constants.TREASURY_TRANSACTION_TYPE.interest.v().equalsIgnoreCase(header.getType()) ? 1 : 0;
        // accountRefType = 2 -> account dùng cho debit detail
        // accountRefType = 1 -> account dùng cho credit detail
        Long debitAccountId = getAccountId(items, 2, index);
        Long creditAccountId = getAccountId(items, 1, index);

        return buildTreasuryTransactionDetails(header, debitAccountId, creditAccountId);
    }

    private Long getAccountId(
            List<AccountRefDTO> items,
            Integer accountRefType,
            int index
    ) {
        return items.stream()
                .filter(item -> Objects.equals(item.getAccountRefType(), accountRefType))
                .map(AccountRefDTO::getRefAccountId)
                .filter(Objects::nonNull)
                .skip(index)
                .findFirst()
                .orElse(null);
    }

    private List<TreasuryTransactionDetail> buildTreasuryTransactionDetails(
            TreasuryTransaction header,
            Long debitAccountId,
            Long creditAccountId
    ) {
        List<TreasuryTransactionDetail> saved = new ArrayList<>();

        BigDecimal totalDue = header.getTotalDue();
        boolean isTax = header.getTaxId() != null;

        // Credit
        TreasuryTransactionDetail credit = new TreasuryTransactionDetail();
        credit.setTreasuryTransactionId(header.getId());
        credit.setIsTax(isTax);
        credit.setTaxId(header.getTaxId());
        credit.setRecordType(1);
        credit.setLocalAmount(totalDue);
        credit.setTransactionAmount(totalDue);
        credit.setBaseAmount(totalDue);
        credit.setAccountId(debitAccountId);
        credit.setDescription(header.getDescription());

        saved.add(credit);

        // Debit
        TreasuryTransactionDetail debit = new TreasuryTransactionDetail();
        debit.setTreasuryTransactionId(header.getId());
        debit.setIsTax(isTax);
        debit.setTaxId(header.getTaxId());
        debit.setRecordType(2);
        debit.setLocalAmount(totalDue.negate());
        debit.setTransactionAmount(totalDue.negate());
        debit.setBaseAmount(totalDue.negate());
        debit.setAccountId(creditAccountId);
        debit.setDescription(header.getDescription());

        saved.add(debit);

        return saved;
    }

    private TreasuryTransaction createTransactionByType(Long cid,
                                                        String uid,
                                                        TreasuryForecast forecast,
                                                        TreasuryProfile profile, String type){

        TreasuryTransaction transaction = TreasuryTransaction.builder()
                .forecastId(forecast.getId())
                .refForecastId(forecast.getId())
                .treasuryProfileId(profile.getId())
                .description(profile.getCode())
                .productTypeId(profile.getProductTypeId())
                .cashflowTypeId(profile.getCashflowTypeId())
                .currencyId(profile.getCurrencyId())
                .transactionTypeId(profile.getTransactionTypeId())
                .cancelStatus(Constants.CANCEL_STATUS_NORMAL)

                .exchangeRate(profile.getExchangeRate())
                .exchangeRateTypeId(profile.getExchangeRateTypeId())
                .exchangeRateType(profile.getExchangeRateType())

                .treasuryType(profile.getTreasuryType())
                .periodFrom(forecast.getPeriodFrom())
                .periodTo(forecast.getPeriodTo())
                .paymentMethod(profile.getPaymentMethod())
                .profileAmount(profile.getAmount())
                .sobId(profile.getSobId())
                .postingType(profile.getPostingType())
                .postingDate(Instant.now())
                .docDate(Instant.now())

                .treasuryTransactionState(Constants.WORKFLOW_STATUS.draft.v())
                .paidAmount(BigDecimal.ZERO)
                .type(type)
                .rootType("TREASURY_TRANSACTION")
                .createBy(uid)
                .companyId(profile.getCompanyId())
                .updateBy(uid)
                .build();

        PeriodDTO period = erpMdModuleService.getPeriodByDate(cid, uid, transaction.getPostingDate());
        if(period == null){ throw new BusinessException(Constants.ValidationCode.period_default_not_found);}
        transaction.setPeriodId(period.getId());
        transaction.setFiscalYearId(period.getFiscalYearId());
        transaction.setCode(sequenceService.nextTreasuryProfileCode(profile.getCompanyId(), SequenceCode.TREASURY_TRANSACTION));
        transaction.setDocumentNumber(treasuryTransactionService.generateCode(cid, uid, transaction.getPostingDate()));
        transaction.setPostingType(Constants.TRANSACTION_POSTING_TYPE.common.v());
        if (Constants.TREASURY_TRANSACTION_TYPE.principal.v().equals(type)) {
            transaction.setTotalDue(forecast.getPrincipalDue());
        }else if (Constants.TREASURY_TRANSACTION_TYPE.interest.v().equals(type)) {
            transaction.setTotalDue(forecast.getInterestDue());
        }

        if (profile.getTreasuryType() == 1){ // treasuryType = 1(cho vay) -> gd thu
            transaction.setCustomerId(profile.getBorrowerId());
            transaction.setBankAccount(profile.getBorrowerBankAccount());
            transaction.setBank(profile.getBorrowerBank());
        }else { // treasuryType = 0(vay) -> gd chi
            transaction.setVendorId(profile.getLenderId());
            transaction.setBankAccount(profile.getLenderBankAccount());
            transaction.setBank(profile.getLenderBank());
        }

        ZoneId zone = ZoneId.systemDefault();
        LocalDate today = LocalDate.now(zone);
        LocalDate periodToDate = transaction.getPeriodTo().atZone(zone).toLocalDate();

        if (periodToDate.isBefore(today)) {
            transaction.setState(Constants.TREASURY_STATE.overdue.v());
        }else {
            transaction.setState(Constants.TREASURY_STATE.pending.v());
        }

        return transaction;
    }

    private BigDecimal calculateCarryInterest(Long treasuryProfileId, Instant currentPeriodFrom) {
        List<TreasuryForecast> previousForecasts = treasuryForecastRepo
                        .findByTreasuryProfileIdAndPeriodToLessThanEqualOrderByPeriodToAsc(
                                treasuryProfileId,
                                currentPeriodFrom
                        );

        BigDecimal carryInterest = BigDecimal.ZERO;

        for (TreasuryForecast forecast : previousForecasts) {
            // Tính unpaid interest của từng kỳ
            BigDecimal unpaidInterest = calculateUnpaidInterest(forecast);

            if (unpaidInterest.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }

            // Chỉ lãi của kỳ COMPOUND mới được carry.
            if (hasCompoundInterest(treasuryProfileId, forecast)) {
                carryInterest = carryInterest.add(unpaidInterest);
            }
        }

        return carryInterest;
    }

    private BigDecimal calculateUnpaidInterest(TreasuryForecast forecast) {
        BigDecimal interestDue = defaultZero(forecast.getInterestDue());

        BigDecimal paidInterest = defaultZero(treasuryTransactionRepo.sumPaidAmountByForecastIdAndType(
                                        forecast.getId(),
                                        Constants.TREASURY_TRANSACTION_TYPE.interest.v()));

        return interestDue.subtract(paidInterest).max(BigDecimal.ZERO);
    }

    private boolean hasCompoundInterest(Long treasuryProfileId, TreasuryForecast forecast) {
        List<TreasuryInterest> interests = treasuryInterestRepo.findInterestPeriods(
                        treasuryProfileId,
                        forecast.getPeriodTo()
                );

        // Lấy các Interest áp dụng trong kỳ
        List<TreasuryInterest> applicableInterests = getApplicableInterests(
                        interests,
                        forecast.getPeriodFrom(),
                        forecast.getPeriodTo());

        if (applicableInterests.isEmpty()) {
            return false;
        }

        // Method của kỳ được xác định bởi interest đang có hiệu lực tại thời điểm bắt đầu kỳ
        return isCompound(applicableInterests.getFirst());
    }

    private BigDecimal calculateCurrentInterest(
            TreasuryForecast forecast,
            Long treasuryProfileId,
            BigDecimal carryInterest
    ) {
        Instant periodFrom = forecast.getPeriodFrom();
        Instant periodTo = forecast.getPeriodTo();

        if (periodFrom == null || periodTo == null) {
            throw new BusinessException("invalid-forecast-period");
        }

        if (!periodFrom.isBefore(periodTo)) {
            throw new BusinessException("invalid-forecast-period");
        }

        List<TreasuryInterest> interests = treasuryInterestRepo.findInterestPeriods(treasuryProfileId, periodTo);

        List<TreasuryInterest> applicableInterests = getApplicableInterests(interests, periodFrom, periodTo);

        if (applicableInterests.isEmpty()) {
            throw new BusinessException("interest-not-found");
        }

        BigDecimal interestBase = defaultZero(forecast.getOpeningPrincipalBalance());

        // Chỉ cộng carry nếu method áp dụng tại đầu kỳ là COMPOUND
        TreasuryInterest firstInterest = applicableInterests.getFirst();

        if (isCompound(firstInterest)) {
            interestBase = interestBase.add(defaultZero(carryInterest));
        }

        // Tính từng segment
        return calculateInterestByPeriods(
                interestBase,
                periodFrom,
                periodTo,
                forecast.getInterestBaseDays(),
                applicableInterests
        );
    }

    private List<TreasuryInterest> getApplicableInterests(
            List<TreasuryInterest> interests,
            Instant periodFrom,
            Instant periodTo
    ) {
        TreasuryInterest initialInterest = interests.stream()
                        .filter(i -> i.getEffectiveDate() != null && !i.getEffectiveDate().isAfter(periodFrom))
                        .max(Comparator.comparing(TreasuryInterest::getEffectiveDate))
                        .orElse(null);

        if (initialInterest == null) {
            throw new BusinessException("interest-not-found");
        }

        List<TreasuryInterest> changes = interests.stream()
                        .filter(i -> i.getEffectiveDate() != null
                                && i.getEffectiveDate().isAfter(periodFrom)
                                && i.getEffectiveDate().isBefore(periodTo))
                        .sorted(Comparator.comparing(TreasuryInterest::getEffectiveDate))
                        .toList();

        List<TreasuryInterest> result = new ArrayList<>();

        result.add(initialInterest);
        result.addAll(changes);

        return result;
    }


    private boolean isCompound(TreasuryInterest interest) {
        return Objects.equals(interest.getCalcMethodCode(), "COMPOUND");
    }

    private BigDecimal calculateInterest(
            BigDecimal interestBase,
            long interestDays,
            int interestBaseDays,
            TreasuryInterest interest
    ) {
        BigDecimal rate = defaultZero(interest.getInterestRate());

        if (rate.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }

        BigDecimal rateDecimal = rate.movePointLeft(2);

        return interestBase
                .multiply(rateDecimal)
                .multiply(BigDecimal.valueOf(interestDays))
                .divide(BigDecimal.valueOf(interestBaseDays), 16, RoundingMode.HALF_UP);
    }

    private void updateForecastAmount(TreasuryForecast forecast, BigDecimal interestDue) {
        BigDecimal principalDue = defaultZero(forecast.getPrincipalDue());

        BigDecimal feeDue = defaultZero(forecast.getFeeDue());

        BigDecimal penaltyDue = defaultZero(forecast.getPenaltyDue());

        interestDue = defaultZero(interestDue);

        BigDecimal totalDue = principalDue
                        .add(interestDue)
                        .add(feeDue)
                        .add(penaltyDue);

        forecast.setInterestDue(round(interestDue));
        forecast.setTotalDue(round(totalDue));
    }

    private BigDecimal defaultZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private BigDecimal calculateInterestByPeriods(
            BigDecimal interestBase,
            Instant periodFrom,
            Instant periodTo,
            Integer interestBaseDays,
            List<TreasuryInterest> interests
    ) {
        int baseDays = Optional.ofNullable(interestBaseDays).orElse(365);

        if (baseDays <= 0) {
            throw new BusinessException("invalid-interest-base-days");
        }

        BigDecimal totalInterest = BigDecimal.ZERO;

        for (int i = 0; i < interests.size(); i++) {

            TreasuryInterest interest = interests.get(i);

            Instant segmentFrom = i == 0 ? periodFrom : interest.getEffectiveDate();

            Instant segmentTo = i + 1 < interests.size() ? interests.get(i + 1).getEffectiveDate() : periodTo;

            if (!segmentFrom.isBefore(segmentTo)) {
                continue;
            }

            long days = ChronoUnit.DAYS.between(segmentFrom, segmentTo);

            if (days <= 0) {
                continue;
            }

            // tính interest
            BigDecimal segmentInterest = calculateInterest(interestBase, days, baseDays, interest);

            totalInterest = totalInterest.add(segmentInterest);
        }

        return totalInterest.setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal round(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value.setScale(0, RoundingMode.HALF_UP);
    }

}
