package com.xdp.erp.accounting.new_feature.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.model.ApTransHeader;
import com.xdp.erp.accounting.model.ArTransHeader;
import com.xdp.erp.accounting.new_feature.constant.ApplicationConstant.ValidationCode;
import com.xdp.erp.accounting.new_feature.dto.*;
import com.xdp.erp.accounting.new_feature.dto.request.AddForecastItemReq;
import com.xdp.erp.accounting.new_feature.dto.request.CashflowForecastFilterReq;
import com.xdp.erp.accounting.new_feature.dto.request.CreateCashflowForecastReq;
import com.xdp.erp.accounting.new_feature.dto.request.UpdateCashflowForecastReq;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastDetail;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastHeader;
import com.xdp.erp.accounting.new_feature.model.ForecastingIndicator;
import com.xdp.erp.accounting.new_feature.repo.CashflowForecastDetailRepo;
import com.xdp.erp.accounting.new_feature.repo.CashflowForecastHeaderRepo;
import com.xdp.erp.accounting.new_feature.repo.ForecastingIndicatorRepo;
import com.xdp.erp.accounting.new_feature.strategy.ForecastDataProviderStrategy;
import com.xdp.erp.accounting.new_feature.strategy.ForecastStrategyRegistry;
import com.xdp.erp.accounting.repo.ApTransHeaderRepo;
import com.xdp.erp.accounting.repo.ArTransHeaderRepo;
import com.xdp.erp.accounting.repo.GlTransDetailsRepo;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.erp.CashflowTypeDTO;
import com.xdp.md.sdk.dto.erp.ErpAccountDTO;
import com.xdp.md.sdk.dto.erp.FiscalYearDTO;
import com.xdp.md.sdk.dto.erp.SetOfBookDTO;
import com.xdp.md.sdk.dto.erp.TransactionTypeDTO;
import com.xdp.md.sdk.enums.ForecastingMethod;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class CashflowForecastService {

    private final CashflowForecastHeaderRepo headerRepo;
    private final CashflowForecastDetailRepo detailRepo;
    private final ForecastingIndicatorRepo indicatorRepo;
    private final ApTransHeaderRepo apTransHeaderRepo;
    private final ArTransHeaderRepo arTransHeaderRepo;
    private final GlTransDetailsRepo glTransDetailsRepo;
    private final ErpMdModuleService erpMdModuleService;
    private final ForecastStrategyRegistry strategyRegistry;
    private final OperationExpressionEvaluator operationEvaluator;
    private final ObjectMapper objectMapper;


    private static final AtomicLong ID_GENERATOR = new AtomicLong(System.currentTimeMillis() * 1000);

    public Page<CashflowForecastHeaderDTO> search(CashflowForecastFilterReq filter, Pageable pageable) {
        if (filter.getStatus() == null) {
            filter.setStatus(1);
        }
        Page<CashflowForecastHeader> entityPage = headerRepo.search(filter, pageable);
        List<CashflowForecastHeaderDTO> dtos = entityPage.getContent().stream()
                .map(this::toHeaderDTO)
                .collect(Collectors.toList());
        return new PageImpl<>(dtos, pageable, entityPage.getTotalElements());
    }

    public CashflowForecastHeaderDTO getById(Long cid, Long id) {
        CashflowForecastHeader header = headerRepo.findByIdAndCompanyIdAndStatus(id, cid, 1)
                .orElseThrow(() -> new BusinessException(ValidationCode.cashflow_forecast_not_found));

        CashflowForecastHeaderDTO dto = toHeaderDTO(header);

        List<CashflowForecastDetail> details = detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(id, 1);
        List<CashflowForecastDetailDTO> detailDtos = details.stream().map(d -> {
            CashflowForecastDetailDTO dDto = toDetailDTO(d);
            dDto.setItems(parseItemsJson(d.getSource()));
            return dDto;
        }).collect(Collectors.toList());

        dto.setDetails(detailDtos);
        return dto;
    }

    public CashflowForecastHeaderDTO getByPeriod(Long cid, String forecastPeriod) {
        CashflowForecastHeader header = headerRepo.findByCompanyIdAndForecastPeriodAndStatus(cid, forecastPeriod, 1)
                .orElseThrow(() -> new BusinessException(ValidationCode.cashflow_forecast_not_found));
        return getById(cid, header.getId());
    }

    @Transactional
    public CashflowForecastHeaderDTO create(Long cid, String uid, CreateCashflowForecastReq req) {
        if (req.getStartDate() == null || req.getEndDate() == null) {
            throw new BusinessException(ValidationCode.cashflow_forecast_date_range_required);
        }
        if (req.getStartDate().isAfter(req.getEndDate())) {
            throw new BusinessException(ValidationCode.cashflow_forecast_start_date_after_end_date);
        }

        if (headerRepo.existsByCompanyIdAndForecastPeriodAndStatus(cid, req.getForecastPeriod(), 1)) {
            throw new BusinessException(ValidationCode.cashflow_forecast_period_already_exists);
        }

        // Kiểm tra khoảng thời gian có nằm trong Năm tài chính hợp lệ không (GET /erp/fiscal-year/list)
        List<FiscalYearDTO> fiscalYears = erpMdModuleService.getFiscalYearDTOs(cid, uid);
        boolean isInFiscalYear = !CollectionUtils.isEmpty(fiscalYears) && fiscalYears.stream()
                .anyMatch(fy -> fy.getStartDate() != null && fy.getEndDate() != null
                        && !req.getStartDate().isBefore(fy.getStartDate())
                        && !req.getEndDate().isAfter(fy.getEndDate()));

        if (!isInFiscalYear) {
            throw new BusinessException(ValidationCode.cashflow_forecast_outside_fiscal_year);
        }

        BigDecimal openingBal = resolveOpeningBalance(cid, uid, req.getStartDate(), req.getOpeningBalance());

        CashflowForecastHeader header = CashflowForecastHeader.builder()
                .companyId(cid)
                .forecastPeriod(req.getForecastPeriod())
                .periodType(StringUtils.hasText(req.getPeriodType()) ? req.getPeriodType() : "MONTH")
                .startDate(req.getStartDate())
                .endDate(req.getEndDate())
                .openingBalance(openingBal)
                .netCashflow(BigDecimal.ZERO)
                .closingBalance(openingBal)
                .description(req.getDescription())
                .status(1)
                .createBy(uid)
                .updateBy(uid)
                .createDate(Instant.now())
                .modifiedDate(Instant.now())
                .build();


        CashflowForecastHeader saved = headerRepo.save(header);
        return getById(cid, saved.getId());
    }

    @Transactional
    public CashflowForecastHeaderDTO update(Long cid, String uid, Long id, UpdateCashflowForecastReq req) {
        CashflowForecastHeader header = headerRepo.findByIdAndCompanyIdAndStatus(id, cid, 1)
                .orElseThrow(() -> new BusinessException(ValidationCode.cashflow_forecast_not_found));

        if (req.getForecastPeriod() != null) {
            header.setForecastPeriod(req.getForecastPeriod());
        }
        if (req.getStartDate() != null) {
            header.setStartDate(req.getStartDate());
        }
        if (req.getEndDate() != null) {
            header.setEndDate(req.getEndDate());
        }
        if (req.getDescription() != null) {
            header.setDescription(req.getDescription());
        }
        if (req.getOpeningBalance() != null) {
            header.setOpeningBalance(req.getOpeningBalance());
            BigDecimal net = header.getNetCashflow() != null ? header.getNetCashflow() : BigDecimal.ZERO;
            header.setClosingBalance(req.getOpeningBalance().add(net));
        }

        header.setUpdateBy(uid);
        header.setModifiedDate(Instant.now());
        headerRepo.save(header);

        return getById(cid, id);
    }

    @Transactional
    public void delete(Long cid, String uid, Long id) {
        CashflowForecastHeader header = headerRepo.findByIdAndCompanyIdAndStatus(id, cid, 1)
                .orElseThrow(() -> new BusinessException(ValidationCode.cashflow_forecast_not_found));

        header.setStatus(0);
        header.setUpdateBy(uid);
        header.setModifiedDate(Instant.now());
        headerRepo.save(header);

        List<CashflowForecastDetail> details = detailRepo.findByForecastHeaderIdOrderBySortAsc(id);
        for (CashflowForecastDetail d : details) {
            d.setStatus(0);
            d.setUpdateBy(uid);
            d.setModifiedDate(Instant.now());
        }
        detailRepo.saveAll(details);

        List<ForecastingIndicator> indicators = indicatorRepo.findByForecastHeaderIdOrderBySortAsc(id);
        for (ForecastingIndicator ind : indicators) {
            ind.setStatus(0);
            ind.setUpdateBy(uid);
            ind.setModifiedDate(Instant.now());
        }
        indicatorRepo.saveAll(indicators);
    }

    @Transactional
    public CashflowForecastHeaderDTO generateForecast(Long cid, String uid, Long headerId) {
        CashflowForecastHeader header = headerRepo.findByIdAndCompanyIdAndStatus(headerId, cid, 1)
                .orElseThrow(() -> new BusinessException(ValidationCode.cashflow_forecast_not_found));

        Instant effectiveEndDate = header.getEndDate() != null
                ? DateTimeUtils.getEndOfDate(header.getEndDate())
                : null;

        // 1. Quét toàn bộ hóa đơn AP và AR hợp lệ trong kỳ
        List<ApTransHeader> apInvoices = apTransHeaderRepo.findApprovedInvoicesForForecast(
                cid, header.getStartDate(), effectiveEndDate
        );
        List<ArTransHeader> arInvoices = arTransHeaderRepo.findApprovedInvoicesForForecast(
                cid, header.getStartDate(), effectiveEndDate
        );

        // 2. Lấy toàn bộ danh mục Loại giao dịch (TransactionType) từ md-service
        List<TransactionTypeDTO> allTransactionTypes = erpMdModuleService.getTransactionTypeDTOs(cid, uid);
        Map<Long, List<TransactionTypeDTO>> transTypesByCashflowId = new HashMap<>();
        if (!CollectionUtils.isEmpty(allTransactionTypes)) {
            transTypesByCashflowId = allTransactionTypes.stream()
                    .filter(t -> t.getCashflowTypeId() != null)
                    .collect(Collectors.groupingBy(TransactionTypeDTO::getCashflowTypeId));
        }

        // 3. Dọn dẹp chi tiết cũ
        detailRepo.deleteByForecastHeaderId(headerId);

        List<CashflowForecastDetail> allDetails = new ArrayList<>();

        // 4. Kiểm tra xem kỳ dự báo này đã có cấu hình ForecastingIndicator chưa
        List<ForecastingIndicator> existingIndicators = indicatorRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(headerId, 1);

        if (CollectionUtils.isEmpty(existingIndicators)) {
            // Lần đầu quét -> Quét theo danh mục Loại dòng tiền (CashflowType) & Snapshot sang ForecastingIndicator
            List<CashflowTypeDTO> allCashflowTypes = erpMdModuleService.getAllCashflowTypes(cid, uid);
            if (CollectionUtils.isEmpty(allCashflowTypes)) {
                throw new BusinessException(ValidationCode.cashflow_forecast_detail_type_not_found);
            }

            List<CashflowTypeDTO> sortedCashflowTypes = new ArrayList<>(allCashflowTypes);
            sortedCashflowTypes.sort(Comparator.comparing(c -> c.getSort() != null ? c.getSort() : 999));
            List<ForecastingIndicator> newIndicators = new ArrayList<>();

            for (CashflowTypeDTO cfType : sortedCashflowTypes) {
                List<CashflowForecastItemDTO> itemDtos = new ArrayList<>();
                BigDecimal sumAmount = BigDecimal.ZERO;

                ForecastingMethod method = resolveForecastingMethod(cfType);

                if (method != null) {
                    Optional<ForecastDataProviderStrategy> strategyOpt = strategyRegistry.getStrategy(method);
                    if (strategyOpt.isPresent()) {
                        List<TransactionTypeDTO> mappedTrans = transTypesByCashflowId.getOrDefault(cfType.getId(), Collections.emptyList());
                        itemDtos = strategyOpt.get().collectForecastItems(
                                cid, uid, header.getStartDate(), effectiveEndDate,
                                cfType, mappedTrans, apInvoices, arInvoices
                        );
                    }

                    for (CashflowForecastItemDTO itemDto : itemDtos) {
                        if (itemDto.getId() == null) {
                            itemDto.setId(ID_GENERATOR.incrementAndGet());
                        }
                        itemDto.setCompanyId(cid);
                        itemDto.setForecastHeaderId(headerId);
                        if (itemDto.getAmount() != null) {
                            sumAmount = sumAmount.add(itemDto.getAmount());
                        }
                    }
                }

                String sourceJson = writeItemsJson(itemDtos);

                CashflowForecastDetail detail = CashflowForecastDetail.builder()
                        .companyId(cid)
                        .forecastHeaderId(headerId)
                        .cashflowTypeId(cfType.getId())
                        .cashflowTypeCode(cfType.getCashflowTypeCode())
                        .cashflowTypeName(cfType.getCashflowTypeName())
                        .description(cfType.getDescription())
                        .nature(cfType.getNature())
                        .natureName(cfType.getNatureName())
                        .cashflowTypeGroup(cfType.getCashflowTypeGroup())
                        .cashflowTypeGroupName(cfType.getCashflowTypeGroupName())
                        .type(cfType.getType())
                        .operation(cfType.getOperation())
                        .forecastingMethod(cfType.getForecastingMethod())
                        .forecastAmount(sumAmount)
                        .sort(cfType.getSort() != null ? cfType.getSort() : 999)
                        .isBold(cfType.getIsBold() != null ? cfType.getIsBold() : 0)
                        .source(sourceJson)
                        .status(1)
                        .createBy(uid)
                        .updateBy(uid)
                        .createDate(Instant.now())
                        .modifiedDate(Instant.now())
                        .build();

                allDetails.add(detail);

                // Tạo bản ghi snapshot ForecastingIndicator cho kỳ này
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
                        .currentValue(sumAmount)
                        .forecastAmount(sumAmount)
                        .source(sourceJson)
                        .isCustom(false)
                        .status(1)
                        .createBy(uid)
                        .updateBy(uid)
                        .createDate(Instant.now())
                        .modifiedDate(Instant.now())
                        .build();

                newIndicators.add(indicator);
            }

            evaluateFormulasAndSave(header, allDetails, newIndicators, uid);
        } else {
            // Đã có cấu hình ForecastingIndicator riêng cho kỳ này -> Quét theo các Chỉ tiêu của kỳ
            for (ForecastingIndicator indicator : existingIndicators) {
                List<CashflowForecastItemDTO> itemDtos = new ArrayList<>();
                BigDecimal sumAmount = BigDecimal.ZERO;

                ForecastingMethod method = indicator.getForecastingMethod();
                if (method == null && StringUtils.hasText(indicator.getNature())) {
                    if ("inflow".equalsIgnoreCase(indicator.getNature().trim())) {
                        method = ForecastingMethod.AR_DIRECT_DUE_DATE;
                    } else if ("outflow".equalsIgnoreCase(indicator.getNature().trim())) {
                        method = ForecastingMethod.AP_DIRECT_DUE_DATE;
                    }
                }

                if (method != null) {
                    Optional<ForecastDataProviderStrategy> strategyOpt = strategyRegistry.getStrategy(method);
                    if (strategyOpt.isPresent()) {
                        CashflowTypeDTO cfProxy = CashflowTypeDTO.builder()
                                .id(indicator.getCashflowTypeId())
                                .cashflowTypeCode(indicator.getCode())
                                .cashflowTypeName(indicator.getName())
                                .nature(indicator.getNature())
                                .natureName(indicator.getNatureName())
                                .forecastingMethod(indicator.getForecastingMethod())
                                .build();

                        List<TransactionTypeDTO> mappedTrans = indicator.getCashflowTypeId() != null
                                ? transTypesByCashflowId.getOrDefault(indicator.getCashflowTypeId(), Collections.emptyList())
                                : Collections.emptyList();

                        itemDtos = strategyOpt.get().collectForecastItems(
                                cid, uid, header.getStartDate(), effectiveEndDate,
                                cfProxy, mappedTrans, apInvoices, arInvoices
                        );
                    }

                    for (CashflowForecastItemDTO itemDto : itemDtos) {
                        if (itemDto.getId() == null) {
                            itemDto.setId(ID_GENERATOR.incrementAndGet());
                        }
                        itemDto.setCompanyId(cid);
                        itemDto.setForecastHeaderId(headerId);
                        if (itemDto.getAmount() != null) {
                            sumAmount = sumAmount.add(itemDto.getAmount());
                        }
                    }
                }

                String sourceJson = writeItemsJson(itemDtos);
                indicator.setForecastAmount(sumAmount);
                indicator.setCurrentValue(sumAmount);
                indicator.setSource(sourceJson);
                indicator.setUpdateBy(uid);
                indicator.setModifiedDate(Instant.now());

                CashflowForecastDetail detail = CashflowForecastDetail.builder()
                        .companyId(cid)
                        .forecastHeaderId(headerId)
                        .cashflowTypeId(indicator.getCashflowTypeId())
                        .cashflowTypeCode(indicator.getCode())
                        .cashflowTypeName(indicator.getName())
                        .description(indicator.getDescription())
                        .nature(indicator.getNature())
                        .natureName(indicator.getNatureName())
                        .cashflowTypeGroup(indicator.getCashflowTypeGroup())
                        .cashflowTypeGroupName(indicator.getCashflowTypeGroupName())
                        .type(indicator.getType())
                        .operation(indicator.getOperation())
                        .forecastingMethod(indicator.getForecastingMethod())
                        .forecastAmount(sumAmount)
                        .sort(indicator.getSort() != null ? indicator.getSort() : 999)
                        .isBold(indicator.getIsBold() != null ? indicator.getIsBold() : 0)
                        .source(sourceJson)
                        .status(1)
                        .createBy(uid)
                        .updateBy(uid)
                        .createDate(Instant.now())
                        .modifiedDate(Instant.now())
                        .build();

                allDetails.add(detail);
            }

            evaluateFormulasAndSave(header, allDetails, existingIndicators, uid);
        }

        return getById(cid, headerId);
    }

    private void evaluateFormulasAndSave(CashflowForecastHeader header,
                                         List<CashflowForecastDetail> allDetails,
                                         List<ForecastingIndicator> indicators,
                                         String uid) {
        Long cid = header.getCompanyId();

        // 1. Map giá trị khởi tạo
        Map<String, BigDecimal> cashflowValues = new HashMap<>();
        for (CashflowForecastDetail d : allDetails) {
            if (StringUtils.hasText(d.getCashflowTypeCode())) {
                cashflowValues.put(d.getCashflowTypeCode(), d.getForecastAmount() != null ? d.getForecastAmount() : BigDecimal.ZERO);
            }
        }

        // 2. Tính toán các phép tính SpEL
        for (CashflowForecastDetail d : allDetails) {
            if (StringUtils.hasText(d.getOperation())) {
                BigDecimal computed = operationEvaluator.evaluate(d.getOperation(), cashflowValues);
                d.setForecastAmount(computed);
                if (StringUtils.hasText(d.getCashflowTypeCode())) {
                    cashflowValues.put(d.getCashflowTypeCode(), computed);
                }
            }
        }

        // 3. Đồng bộ giá trị sau tính toán sang danh sách ForecastingIndicator
        for (ForecastingIndicator ind : indicators) {
            if (StringUtils.hasText(ind.getCode()) && cashflowValues.containsKey(ind.getCode())) {
                BigDecimal val = cashflowValues.get(ind.getCode());
                ind.setForecastAmount(val);
                ind.setCurrentValue(val);
            }
        }

        detailRepo.saveAll(allDetails);
        indicatorRepo.saveAll(indicators);

        // 4. Tính toán Dòng tiền thuần và Tiền cuối kỳ
        BigDecimal totalInflow = allDetails.stream()
                .filter(d -> "inflow".equalsIgnoreCase(d.getNature()) && !StringUtils.hasText(d.getOperation()))
                .map(d -> d.getForecastAmount() != null ? d.getForecastAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalOutflow = allDetails.stream()
                .filter(d -> "outflow".equalsIgnoreCase(d.getNature()) && !StringUtils.hasText(d.getOperation()))
                .map(d -> d.getForecastAmount() != null ? d.getForecastAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Xác định lại OpeningBalance nếu cần (ưu tiên kỳ trước có closing balance, nếu chưa có thì lấy GL Actual Cash)
        if (header.getOpeningBalance() == null || header.getOpeningBalance().compareTo(BigDecimal.ZERO) == 0) {
            header.setOpeningBalance(resolveOpeningBalance(cid, uid, header.getStartDate(), null));
        } else {
            Optional<CashflowForecastHeader> prevPeriod = headerRepo
                    .findFirstByCompanyIdAndStatusAndStartDateLessThanOrderByStartDateDesc(cid, 1, header.getStartDate());
            if (prevPeriod.isPresent() && prevPeriod.get().getClosingBalance() != null && prevPeriod.get().getClosingBalance().compareTo(BigDecimal.ZERO) != 0) {
                header.setOpeningBalance(prevPeriod.get().getClosingBalance());
            }
        }

        BigDecimal opening = header.getOpeningBalance() != null ? header.getOpeningBalance() : BigDecimal.ZERO;
        BigDecimal net = totalInflow.subtract(totalOutflow);
        BigDecimal closing = opening.add(net);

        header.setNetCashflow(net);
        header.setClosingBalance(closing);
        header.setUpdateBy(uid);
        header.setModifiedDate(Instant.now());
        headerRepo.save(header);

        // Đẩy xuôi dòng (Forward Roll-Forward) sang kỳ kế tiếp nếu kỳ kế tiếp đã tồn tại
        syncOpeningBalanceToNextPeriod(cid, header);
    }

    public BigDecimal resolveOpeningBalance(Long cid, String uid, Instant startDate, BigDecimal requestedOpeningBalance) {
        // Tầng 1: Người dùng chủ động nhập số dư đầu kỳ
        if (requestedOpeningBalance != null) {
            return requestedOpeningBalance;
        }

        // Tầng 2: Kế thừa từ Tồn cuối kỳ của kỳ trước liền kề (nếu đã generate và có số dư != 0)
        Optional<CashflowForecastHeader> prevPeriodOpt = headerRepo
                .findFirstByCompanyIdAndStatusAndStartDateLessThanOrderByStartDateDesc(cid, 1, startDate);
        if (prevPeriodOpt.isPresent()) {
            CashflowForecastHeader prevPeriod = prevPeriodOpt.get();
            if (prevPeriod.getClosingBalance() != null && prevPeriod.getClosingBalance().compareTo(BigDecimal.ZERO) != 0) {
                return prevPeriod.getClosingBalance();
            }
        }

        // Tầng 3: Lấy số dư thực tế từ Sổ cái Kế toán (TK 111, 112, 128...) tại thời điểm startDate
        try {
            List<SetOfBookDTO> sobs = erpMdModuleService.getSetOfBookDTOs(cid, uid);
            Long sobId = !CollectionUtils.isEmpty(sobs) ? sobs.get(0).getId() : null;
            if (sobId != null) {
                List<ErpAccountDTO> accounts = erpMdModuleService.listAccountBySobId(cid, uid, sobId);
                if (!CollectionUtils.isEmpty(accounts)) {
                    List<Long> cashAccountIds = accounts.stream()
                            .filter(a -> a.getId() != null && (
                                    Integer.valueOf(1).equals(a.getAccountType()) // ACCOUNT_TYPE_MONEY
                                    || (a.getAccountCode() != null && (
                                            a.getAccountCode().startsWith("111")
                                            || a.getAccountCode().startsWith("112")
                                            || a.getAccountCode().startsWith("128")
                                    ))
                            ))
                            .map(ErpAccountDTO::getId)
                            .collect(Collectors.toList());

                    if (!CollectionUtils.isEmpty(cashAccountIds)) {
                        BigDecimal actualBalance = glTransDetailsRepo.calculateActualCashBalance(cid, cashAccountIds, startDate);
                        if (actualBalance != null && actualBalance.compareTo(BigDecimal.ZERO) != 0) {
                            return actualBalance;
                        }
                    }
                }
            }
        } catch (Exception ex) {
            log.warn("Could not calculate actual cash balance from GL for cid={}, date={}: {}", cid, startDate, ex.getMessage());
        }

        // Tầng 4: Mặc định bằng 0 nếu không có dữ liệu
        return BigDecimal.ZERO;
    }

    private void syncOpeningBalanceToNextPeriod(Long cid, CashflowForecastHeader currentHeader) {
        Optional<CashflowForecastHeader> nextPeriodOpt = headerRepo
                .findFirstByCompanyIdAndStatusAndStartDateGreaterThanOrderByStartDateAsc(cid, 1, currentHeader.getStartDate());
        if (nextPeriodOpt.isPresent()) {
            CashflowForecastHeader nextHeader = nextPeriodOpt.get();
            nextHeader.setOpeningBalance(currentHeader.getClosingBalance());
            BigDecimal nextNet = nextHeader.getNetCashflow() != null ? nextHeader.getNetCashflow() : BigDecimal.ZERO;
            nextHeader.setClosingBalance(currentHeader.getClosingBalance().add(nextNet));
            nextHeader.setModifiedDate(Instant.now());
            headerRepo.save(nextHeader);
        }
    }


    public List<CashflowForecastItemDTO> getDetails(Long headerId) {
        return getDetails(headerId, null, null, null);
    }

    public List<CashflowForecastItemDTO> getDetails(Long headerId, Instant fromDate, Instant toDate, String cashflowTypeCode) {
        List<CashflowForecastDetail> details = detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(headerId, 1);
        List<CashflowForecastItemDTO> allItems = new ArrayList<>();

        for (CashflowForecastDetail detail : details) {
            if (cashflowTypeCode == null || cashflowTypeCode.equalsIgnoreCase(detail.getCashflowTypeCode())) {
                List<CashflowForecastItemDTO> items = parseItemsJson(detail.getSource());
                for (CashflowForecastItemDTO item : items) {
                    boolean matchFrom = (fromDate == null || (item.getForecastDate() != null && !item.getForecastDate().isBefore(fromDate)));
                    boolean matchTo = (toDate == null || (item.getForecastDate() != null && !item.getForecastDate().isAfter(toDate)));
                    if (matchFrom && matchTo) {
                        allItems.add(item);
                    }
                }
            }
        }

        return allItems;
    }

    @Transactional
    public CashflowForecastItemDTO addManualItem(Long cid, String uid, Long headerId, AddForecastItemReq req) {
        CashflowForecastHeader header = headerRepo.findByIdAndCompanyIdAndStatus(headerId, cid, 1)
                .orElseThrow(() -> new BusinessException(ValidationCode.cashflow_forecast_not_found));

        List<CashflowForecastDetail> details = detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(headerId, 1);
        CashflowForecastDetail targetDetail = details.stream()
                .filter(d -> (req.getCashflowTypeId() != null && req.getCashflowTypeId().equals(d.getCashflowTypeId()))
                        || (StringUtils.hasText(req.getCashflowTypeCode()) && req.getCashflowTypeCode().equalsIgnoreCase(d.getCashflowTypeCode())))
                .findFirst()
                .orElseThrow(() -> new BusinessException(ValidationCode.cashflow_forecast_detail_type_not_found));

        List<CashflowForecastItemDTO> items = parseItemsJson(targetDetail.getSource());

        CashflowForecastItemDTO newItem = CashflowForecastItemDTO.builder()
                .id(ID_GENERATOR.incrementAndGet())
                .companyId(cid)
                .forecastHeaderId(headerId)
                .cashflowTypeId(targetDetail.getCashflowTypeId())
                .cashflowTypeCode(targetDetail.getCashflowTypeCode())
                .cashflowTypeName(targetDetail.getCashflowTypeName())
                .transactionTypeId(req.getTransactionTypeId())
                .forecastDate(req.getForecastDate() != null ? req.getForecastDate() : header.getStartDate())
                .documentNo(req.getDocumentNo())
                .source("MANUAL")
                .forecastingMethod("MANUAL")
                .amount(req.getAmount() != null ? req.getAmount() : BigDecimal.ZERO)
                .description(req.getDescription())
                .status(1)
                .build();

        items.add(newItem);

        BigDecimal newSum = items.stream()
                .map(i -> i.getAmount() != null ? i.getAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        targetDetail.setForecastAmount(newSum);
        targetDetail.setSource(writeItemsJson(items));
        targetDetail.setUpdateBy(uid);
        targetDetail.setModifiedDate(Instant.now());
        detailRepo.save(targetDetail);

        return newItem;
    }

    @Transactional
    public void deleteItem(Long cid, String uid, Long headerId, String cashflowTypeCode, Long itemId) {
        CashflowForecastHeader header = headerRepo.findByIdAndCompanyIdAndStatus(headerId, cid, 1)
                .orElseThrow(() -> new BusinessException(ValidationCode.cashflow_forecast_not_found));

        List<CashflowForecastDetail> details = detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(headerId, 1);
        CashflowForecastDetail targetDetail = details.stream()
                .filter(d -> d.getCashflowTypeCode().equalsIgnoreCase(cashflowTypeCode))
                .findFirst()
                .orElseThrow(() -> new BusinessException(ValidationCode.cashflow_forecast_detail_type_not_found));

        List<CashflowForecastItemDTO> items = parseItemsJson(targetDetail.getSource());
        items.removeIf(i -> itemId.equals(i.getId()));

        BigDecimal newSum = items.stream()
                .map(i -> i.getAmount() != null ? i.getAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        targetDetail.setForecastAmount(newSum);
        targetDetail.setSource(writeItemsJson(items));
        targetDetail.setUpdateBy(uid);
        targetDetail.setModifiedDate(Instant.now());
        detailRepo.save(targetDetail);
    }

    private ForecastingMethod resolveForecastingMethod(CashflowTypeDTO cfType) {
        if (cfType.getForecastingMethod() != null) {
            return cfType.getForecastingMethod();
        }
        if (StringUtils.hasText(cfType.getNature())) {
            if ("inflow".equalsIgnoreCase(cfType.getNature().trim())) {
                return ForecastingMethod.AR_DIRECT_DUE_DATE;
            } else if ("outflow".equalsIgnoreCase(cfType.getNature().trim())) {
                return ForecastingMethod.AP_DIRECT_DUE_DATE;
            }
        }
        if (cfType.getCashflowTypeCode() != null) {
            String code = cfType.getCashflowTypeCode().toUpperCase();
            if (code.contains("inflow")) {
                return ForecastingMethod.AR_DIRECT_DUE_DATE;
            } else if (code.contains("outflow")) {
                return ForecastingMethod.AP_DIRECT_DUE_DATE;
            }
        }
        return null;
    }

    private List<CashflowForecastItemDTO> parseItemsJson(String sourceJson) {
        if (!StringUtils.hasText(sourceJson)) {
            return new ArrayList<>();
        }
        try {
            return objectMapper.readValue(sourceJson, new TypeReference<List<CashflowForecastItemDTO>>() {});
        } catch (Exception ex) {
            log.warn("Error parsing forecast items JSON: {}", ex.getMessage());
            return new ArrayList<>();
        }
    }

    private String writeItemsJson(List<CashflowForecastItemDTO> items) {
        if (items == null || items.isEmpty()) {
            return "[]";
        }
        try {
            return objectMapper.writeValueAsString(items);
        } catch (Exception ex) {
            log.warn("Error serializing forecast items to JSON: {}", ex.getMessage());
            return "[]";
        }
    }

    private CashflowForecastHeaderDTO toHeaderDTO(CashflowForecastHeader entity) {
        return CashflowForecastHeaderDTO.builder()
                .id(entity.getId())
                .companyId(entity.getCompanyId())
                .forecastPeriod(entity.getForecastPeriod())
                .periodType(entity.getPeriodType())
                .startDate(entity.getStartDate())
                .endDate(entity.getEndDate())
                .openingBalance(entity.getOpeningBalance())
                .netCashflow(entity.getNetCashflow())
                .closingBalance(entity.getClosingBalance())
                .description(entity.getDescription())
                .status(entity.getStatus())
                .createBy(entity.getCreateBy())
                .createDate(entity.getCreateDate())
                .updateBy(entity.getUpdateBy())
                .modifiedDate(entity.getModifiedDate())
                .build();
    }

    private CashflowForecastDetailDTO toDetailDTO(CashflowForecastDetail entity) {
        return CashflowForecastDetailDTO.builder()
                .id(entity.getId())
                .companyId(entity.getCompanyId())
                .forecastHeaderId(entity.getForecastHeaderId())
                .cashflowTypeId(entity.getCashflowTypeId())
                .cashflowTypeCode(entity.getCashflowTypeCode())
                .cashflowTypeName(entity.getCashflowTypeName())
                .description(entity.getDescription())
                .nature(entity.getNature())
                .natureName(entity.getNatureName())
                .cashflowTypeGroup(entity.getCashflowTypeGroup())
                .cashflowTypeGroupName(entity.getCashflowTypeGroupName())
                .type(entity.getType())
                .operation(entity.getOperation())
                .forecastingMethod(entity.getForecastingMethod())
                .forecastAmount(entity.getForecastAmount())
                .source(entity.getSource())
                .sort(entity.getSort())
                .isBold(entity.getIsBold())
                .status(entity.getStatus())
                .build();
    }
}
