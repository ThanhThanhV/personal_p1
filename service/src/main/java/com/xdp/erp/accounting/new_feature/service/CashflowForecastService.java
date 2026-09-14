package com.xdp.erp.accounting.new_feature.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import com.xdp.erp.accounting.new_feature.dto.request.BulkUpdateForecastItemsReq;
import com.xdp.erp.accounting.new_feature.dto.AvailableForecastDocumentDTO;
import com.xdp.erp.accounting.new_feature.provider.DocumentSearchCriteria;
import com.xdp.erp.accounting.new_feature.provider.ForecastDocumentSourceProvider;
import com.xdp.erp.accounting.new_feature.provider.ForecastDocumentSourceRegistry;
import com.xdp.erp.accounting.new_feature.strategy.ForecastDataProviderStrategy;
import com.xdp.erp.accounting.new_feature.strategy.ForecastStrategyRegistry;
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
    private final GlTransDetailsRepo glTransDetailsRepo;
    private final ErpMdModuleService erpMdModuleService;
    private final ForecastStrategyRegistry strategyRegistry;
    private final ForecastDocumentSourceRegistry documentSourceRegistry;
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

        // 2. Dọn dẹp chi tiết cũ
        detailRepo.deleteByForecastHeaderId(headerId);

        List<CashflowForecastDetail> allDetails = new ArrayList<>();

        // 3. Khởi tạo hoặc lấy danh sách ForecastingIndicator cho kỳ này
        List<ForecastingIndicator> indicators = indicatorRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(headerId, 1);
        Map<Long, CashflowTypeDTO> cashflowTypeMap = Collections.emptyMap();
        if (CollectionUtils.isEmpty(indicators)) {
            // Lần đầu quét -> Lấy theo Master Data CashflowType và tạo snapshot ForecastingIndicator
            List<CashflowTypeDTO> allCashflowTypes = erpMdModuleService.getAllCashflowTypes(cid, uid);
            if (CollectionUtils.isEmpty(allCashflowTypes)) {
                throw new BusinessException(ValidationCode.cashflow_forecast_detail_type_not_found);
            }
            cashflowTypeMap = allCashflowTypes.stream()
                    .filter(c -> c.getId() != null)
                    .collect(Collectors.toMap(CashflowTypeDTO::getId, c -> c, (a, b) -> a));

            List<CashflowTypeDTO> sortedCashflowTypes = new ArrayList<>(allCashflowTypes);
            sortedCashflowTypes.sort(Comparator.comparing(c -> c.getSort() != null ? c.getSort() : 999));

            indicators = sortedCashflowTypes.stream().map(cfType -> ForecastingIndicator.builder()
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
                    .isCustom(false)
                    .status(1)
                    .createBy(uid)
                    .updateBy(uid)
                    .createDate(Instant.now())
                    .modifiedDate(Instant.now())
                    .build()
            ).collect(Collectors.toList());
        } else {
            try {
                List<CashflowTypeDTO> allCashflowTypes = erpMdModuleService.getAllCashflowTypes(cid, uid);
                if (!CollectionUtils.isEmpty(allCashflowTypes)) {
                    cashflowTypeMap = allCashflowTypes.stream()
                            .filter(c -> c.getId() != null)
                            .collect(Collectors.toMap(CashflowTypeDTO::getId, c -> c, (a, b) -> a));
                }
            } catch (Exception ex) {
                log.debug("Get cashflow types for existing indicators error: {}", ex.getMessage());
            }
        }

        // 4. Quét và thu thập dữ liệu dự báo cho từng chỉ tiêu
        for (ForecastingIndicator indicator : indicators) {
            List<CashflowForecastItemDTO> itemDtos = new ArrayList<>();
            BigDecimal sumAmount = BigDecimal.ZERO;

            ForecastingMethod method = resolveForecastingMethod(indicator.getForecastingMethod(), indicator.getNature(), indicator.getCode());

            if (method != null) {
                Optional<ForecastDataProviderStrategy> strategyOpt = strategyRegistry.getStrategy(method);
                if (strategyOpt.isPresent()) {
                    CashflowTypeDTO liveCf = null;
                    if (indicator.getCashflowTypeId() != null) {
                        liveCf = cashflowTypeMap.get(indicator.getCashflowTypeId());
                    }
                    if (liveCf == null && StringUtils.hasText(indicator.getCode())) {
                        liveCf = cashflowTypeMap.values().stream()
                                .filter(c -> indicator.getCode().equalsIgnoreCase(c.getCashflowTypeCode()))
                                .findFirst()
                                .orElse(null);
                    }
                    List<String> forecastSources = liveCf != null ? liveCf.getForecastSources() : null;

                    CashflowTypeDTO cfProxy = CashflowTypeDTO.builder()
                            .id(indicator.getCashflowTypeId())
                            .cashflowTypeCode(indicator.getCode())
                            .cashflowTypeName(indicator.getName())
                            .description(indicator.getDescription())
                            .cashflowTypeGroup(indicator.getCashflowTypeGroup())
                            .cashflowTypeGroupName(indicator.getCashflowTypeGroupName())
                            .nature(indicator.getNature())
                            .natureName(indicator.getNatureName())
                            .type(indicator.getType())
                            .operation(indicator.getOperation())
                            .forecastingMethod(indicator.getForecastingMethod())
                            .sort(indicator.getSort())
                            .isBold(indicator.getIsBold())
                            .forecastSources(forecastSources)
                            .build();

                    itemDtos = strategyOpt.get().collectForecastItems(
                            cid, uid, header.getStartDate(), effectiveEndDate,
                            cfProxy, Collections.emptyList()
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

        evaluateFormulasAndSave(header, allDetails, indicators, uid);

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
                BigDecimal amt = d.getForecastAmount() != null ? d.getForecastAmount() : BigDecimal.ZERO;
                cashflowValues.put(d.getCashflowTypeCode(), amt);
                cashflowValues.put(d.getCashflowTypeCode().toUpperCase(), amt);
            }
        }

        // 2. Tính toán các phép tính SpEL
        for (CashflowForecastDetail d : allDetails) {
            if (StringUtils.hasText(d.getOperation())) {
                BigDecimal computed = operationEvaluator.evaluate(d.getOperation(), cashflowValues);
                d.setForecastAmount(computed);
                if (StringUtils.hasText(d.getCashflowTypeCode())) {
                    cashflowValues.put(d.getCashflowTypeCode(), computed);
                    cashflowValues.put(d.getCashflowTypeCode().toUpperCase(), computed);
                }
            }
        }

        // 3. Đồng bộ giá trị sau tính toán sang danh sách ForecastingIndicator
        for (ForecastingIndicator ind : indicators) {
            if (StringUtils.hasText(ind.getCode())) {
                BigDecimal val = cashflowValues.get(ind.getCode());
                if (val == null) {
                    val = cashflowValues.get(ind.getCode().toUpperCase());
                }
                if (val != null) {
                    ind.setForecastAmount(val);
                    ind.setCurrentValue(val);
                    ind.setUpdateBy(uid);
                    ind.setModifiedDate(Instant.now());
                }
            }
        }

        detailRepo.saveAll(allDetails);
        indicatorRepo.saveAll(indicators);

        // 4. Tính toán Dòng tiền thuần và Tiền cuối kỳ
        BigDecimal totalInflow = allDetails.stream()
                .filter(d -> (d.getStatus() == null || d.getStatus() == 1)
                        && "inflow".equalsIgnoreCase(d.getNature())
                        && !StringUtils.hasText(d.getOperation()))
                .map(d -> d.getForecastAmount() != null ? d.getForecastAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalOutflow = allDetails.stream()
                .filter(d -> (d.getStatus() == null || d.getStatus() == 1)
                        && "outflow".equalsIgnoreCase(d.getNature())
                        && !StringUtils.hasText(d.getOperation()))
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

    private void recalculateAndSyncAll(CashflowForecastHeader header, List<CashflowForecastDetail> allDetails, String uid) {
        List<ForecastingIndicator> indicators = indicatorRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(header.getId(), 1);
        Map<String, String> sourceByCode = allDetails.stream()
                .filter(d -> StringUtils.hasText(d.getCashflowTypeCode()))
                .collect(Collectors.toMap(d -> d.getCashflowTypeCode().toUpperCase(), d -> d.getSource() != null ? d.getSource() : "[]", (a, b) -> a));

        if (!CollectionUtils.isEmpty(indicators)) {
            for (ForecastingIndicator ind : indicators) {
                if (StringUtils.hasText(ind.getCode()) && sourceByCode.containsKey(ind.getCode().toUpperCase())) {
                    ind.setSource(sourceByCode.get(ind.getCode().toUpperCase()));
                    ind.setUpdateBy(uid);
                    ind.setModifiedDate(Instant.now());
                }
            }
        }

        evaluateFormulasAndSave(header, allDetails, indicators != null ? indicators : Collections.emptyList(), uid);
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

        // Kiểm tra trùng lặp documentNo trong toàn bộ kỳ dự báo
        if (StringUtils.hasText(req.getDocumentNo())) {
            boolean isDuplicate = details.stream()
                    .flatMap(d -> parseItemsJson(d.getSource()).stream())
                    .anyMatch(i -> req.getDocumentNo().equalsIgnoreCase(i.getDocumentNo()));
            if (isDuplicate) {
                throw new BusinessException("Chứng từ [" + req.getDocumentNo() + "] đã tồn tại trong kỳ dự báo này!");
            }
        }

        List<CashflowForecastItemDTO> items = parseItemsJson(targetDetail.getSource());
        CashflowForecastItemDTO newItem = buildItemFromRequest(cid, headerId, header.getStartDate(), targetDetail, req);
        items.add(newItem);

        targetDetail.setSource(writeItemsJson(items));
        targetDetail.setUpdateBy(uid);
        targetDetail.setModifiedDate(Instant.now());

        if (!StringUtils.hasText(targetDetail.getOperation())) {
            targetDetail.setForecastAmount(calculateDetailSum(items));
        }

        recalculateAndSyncAll(header, details, uid);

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

        targetDetail.setSource(writeItemsJson(items));
        targetDetail.setUpdateBy(uid);
        targetDetail.setModifiedDate(Instant.now());

        if (!StringUtils.hasText(targetDetail.getOperation())) {
            targetDetail.setForecastAmount(calculateDetailSum(items));
        }

        recalculateAndSyncAll(header, details, uid);
    }

    public List<AvailableForecastDocumentDTO> getAvailableDocuments(Long cid, Long headerId, String source, String cashflowTypeCode, String keyword, Instant fromDate, Instant toDate) {
        return getAvailableDocuments(cid, "system", headerId, source, cashflowTypeCode, keyword, fromDate, toDate, false);
    }

    public List<AvailableForecastDocumentDTO> getAvailableDocuments(Long cid, String uid, Long headerId, String source, String cashflowTypeCode, String keyword, Instant fromDate, Instant toDate) {
        return getAvailableDocuments(cid, uid, headerId, source, cashflowTypeCode, keyword, fromDate, toDate, false);
    }

    public List<AvailableForecastDocumentDTO> getAvailableDocuments(Long cid, String uid, Long headerId, String source, String cashflowTypeCode, String keyword, Instant fromDate, Instant toDate, Boolean includeOverdue) {
        CashflowForecastHeader header = headerRepo.findByIdAndCompanyIdAndStatus(headerId, cid, 1)
                .orElseThrow(() -> new BusinessException(ValidationCode.cashflow_forecast_not_found));

        List<CashflowForecastDetail> details = detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(headerId, 1);

        Set<String> existingDocNos = new HashSet<>();
        Set<String> existingRefIds = new HashSet<>();
        for (CashflowForecastDetail detail : details) {
            List<CashflowForecastItemDTO> items = parseItemsJson(detail.getSource());
            for (CashflowForecastItemDTO item : items) {
                if (StringUtils.hasText(item.getDocumentNo())) {
                    existingDocNos.add(item.getDocumentNo().trim().toLowerCase());
                }
                if (StringUtils.hasText(item.getRefDocumentId())) {
                    existingRefIds.add(item.getRefDocumentId().trim());
                }
            }
        }

        Instant effectiveStartDate = fromDate != null ? fromDate : header.getStartDate();
        Instant effectiveEndDate = toDate != null ? DateTimeUtils.getEndOfDate(toDate) : (header.getEndDate() != null ? DateTimeUtils.getEndOfDate(header.getEndDate()) : null);

        String targetNature = null;
        ForecastingMethod targetMethod = null;
        Long targetCashflowTypeId = null;
        CashflowTypeDTO matchedCf = null;
        if (StringUtils.hasText(cashflowTypeCode)) {
            CashflowForecastDetail targetDetail = details.stream()
                    .filter(d -> d.getCashflowTypeCode() != null && d.getCashflowTypeCode().equalsIgnoreCase(cashflowTypeCode.trim()))
                    .findFirst()
                    .orElse(null);

            if (targetDetail != null) {
                targetNature = targetDetail.getNature();
                targetMethod = targetDetail.getForecastingMethod();
                targetCashflowTypeId = targetDetail.getCashflowTypeId();
            }

            try {
                List<CashflowTypeDTO> allCfTypes = erpMdModuleService.getAllCashflowTypes(cid, uid);
                if (!CollectionUtils.isEmpty(allCfTypes)) {
                    final Long cfIdToMatch = targetCashflowTypeId;
                    matchedCf = allCfTypes.stream()
                            .filter(c -> (cfIdToMatch != null && Objects.equals(c.getId(), cfIdToMatch))
                                    || (cashflowTypeCode.equalsIgnoreCase(c.getCashflowTypeCode())))
                            .findFirst()
                            .orElse(null);
                    if (matchedCf != null) {
                        if (targetCashflowTypeId == null) {
                            targetCashflowTypeId = matchedCf.getId();
                        }
                        if (targetNature == null) {
                            targetNature = matchedCf.getNature();
                        }
                        if (targetMethod == null) {
                            targetMethod = matchedCf.getForecastingMethod();
                        }
                    }
                }
            } catch (Exception ex) {
                log.debug("Get cashflow type by code error: {}", ex.getMessage());
            }
        }

        boolean effectiveIncludeOverdue = Boolean.TRUE.equals(includeOverdue);
        DocumentSearchCriteria criteria = DocumentSearchCriteria.builder()
                .companyId(cid)
                .uid(uid)
                .fromDate(effectiveStartDate)
                .toDate(effectiveEndDate)
                .source(source)
                .nature(targetNature)
                .cashflowTypeId(targetCashflowTypeId)
                .cashflowTypeCode(cashflowTypeCode)
                .forecastingMethod(targetMethod)
                .excludedDocNos(existingDocNos)
                .excludedRefIds(existingRefIds)
                .keyword(keyword)
                .includeOverdue(effectiveIncludeOverdue)
                .build();

        List<ForecastDocumentSourceProvider> activeProviders;
        if (StringUtils.hasText(source)) {
            activeProviders = documentSourceRegistry.getProviders(source, targetNature);
        } else if (targetMethod != null) {
            activeProviders = documentSourceRegistry.getProvidersForMethod(targetMethod).stream()
                    .filter(p -> !"HISTORICAL".equalsIgnoreCase(p.getSource()))
                    .collect(Collectors.toList());
        } else {
            activeProviders = documentSourceRegistry.getProviders(null, targetNature).stream()
                    .filter(p -> !"HISTORICAL".equalsIgnoreCase(p.getSource()))
                    .collect(Collectors.toList());
        }

        // Lọc theo forecastSources được cấu hình nếu không chỉ định param source
        if (!StringUtils.hasText(source) && matchedCf != null && !CollectionUtils.isEmpty(matchedCf.getForecastSources())) {
            Set<String> allowedSources = matchedCf.getForecastSources().stream()
                    .filter(StringUtils::hasText)
                    .flatMap(s -> Arrays.stream(s.split(",")))
                    .map(String::trim)
                    .map(String::toUpperCase)
                    .filter(StringUtils::hasText)
                    .collect(Collectors.toSet());
            if (!allowedSources.isEmpty()) {
                activeProviders = activeProviders.stream()
                        .filter(p -> allowedSources.contains(p.getSource().toUpperCase()))
                        .collect(Collectors.toList());
            }
        }

        List<AvailableForecastDocumentDTO> results = new ArrayList<>();
        for (ForecastDocumentSourceProvider provider : activeProviders) {
            try {
                List<AvailableForecastDocumentDTO> docs = provider.fetchDocuments(criteria);
                if (!CollectionUtils.isEmpty(docs)) {
                    results.addAll(docs);
                }
            } catch (Exception ex) {
                log.warn("Fetch documents from provider [{}] error: {}", provider.getSource(), ex.getMessage());
            }
        }

        results.sort(Comparator.comparing(AvailableForecastDocumentDTO::getForecastDate, Comparator.nullsLast(Comparator.naturalOrder())));

        return results;
    }

    @Transactional
    public void bulkUpdateItems(Long cid, String uid, Long headerId, BulkUpdateForecastItemsReq req) {
        CashflowForecastHeader header = headerRepo.findByIdAndCompanyIdAndStatus(headerId, cid, 1)
                .orElseThrow(() -> new BusinessException(ValidationCode.cashflow_forecast_not_found));

        List<CashflowForecastDetail> details = detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(headerId, 1);
        Map<String, CashflowForecastDetail> detailByCode = details.stream()
                .filter(d -> StringUtils.hasText(d.getCashflowTypeCode()))
                .collect(Collectors.toMap(d -> d.getCashflowTypeCode().toUpperCase(), d -> d, (a, b) -> a));

        Map<String, List<CashflowForecastItemDTO>> itemsByCode = new HashMap<>();
        for (CashflowForecastDetail detail : details) {
            String code = detail.getCashflowTypeCode().toUpperCase();
            itemsByCode.put(code, new ArrayList<>(parseItemsJson(detail.getSource())));
        }

        // 1. Kiểm tra trùng lặp cho các addedItems
        if (!CollectionUtils.isEmpty(req.getAddedItems())) {
            Set<String> allExistingDocNos = itemsByCode.values().stream()
                    .flatMap(List::stream)
                    .map(CashflowForecastItemDTO::getDocumentNo)
                    .filter(StringUtils::hasText)
                    .map(s -> s.trim().toLowerCase())
                    .collect(Collectors.toSet());

            Set<String> batchDocNos = new HashSet<>();
            for (AddForecastItemReq itemReq : req.getAddedItems()) {
                if (StringUtils.hasText(itemReq.getDocumentNo())) {
                    String norm = itemReq.getDocumentNo().trim().toLowerCase();
                    if (allExistingDocNos.contains(norm) || batchDocNos.contains(norm)) {
                        throw new BusinessException("Chứng từ [" + itemReq.getDocumentNo() + "] đã tồn tại trong kỳ dự báo!");
                    }
                    batchDocNos.add(norm);
                }

                String code = StringUtils.hasText(itemReq.getCashflowTypeCode()) ? itemReq.getCashflowTypeCode().toUpperCase() : null;
                CashflowForecastDetail targetDetail = code != null ? detailByCode.get(code) : null;
                if (targetDetail == null) {
                    throw new BusinessException(ValidationCode.cashflow_forecast_detail_type_not_found);
                }

                CashflowForecastItemDTO newItem = buildItemFromRequest(cid, headerId, header.getStartDate(), targetDetail, itemReq);
                itemsByCode.get(code).add(newItem);
            }
        }

        // 2. Cập nhật status (Sử dụng / Ngưng sử dụng) cho các items
        if (!CollectionUtils.isEmpty(req.getItemStatusUpdates())) {
            for (BulkUpdateForecastItemsReq.ItemStatusUpdateDTO su : req.getItemStatusUpdates()) {
                if (su.getItemId() == null) continue;
                String code = StringUtils.hasText(su.getCashflowTypeCode()) ? su.getCashflowTypeCode().toUpperCase() : null;

                if (code != null && itemsByCode.containsKey(code)) {
                    for (CashflowForecastItemDTO item : itemsByCode.get(code)) {
                        if (su.getItemId().equals(item.getId())) {
                            item.setStatus(su.getStatus() != null ? su.getStatus() : 1);
                        }
                    }
                } else {
                    for (List<CashflowForecastItemDTO> itemList : itemsByCode.values()) {
                        for (CashflowForecastItemDTO item : itemList) {
                            if (su.getItemId().equals(item.getId())) {
                                item.setStatus(su.getStatus() != null ? su.getStatus() : 1);
                            }
                        }
                    }
                }
            }
        }

        // 3. Xóa các items nếu có
        if (!CollectionUtils.isEmpty(req.getDeletedItems())) {
            for (BulkUpdateForecastItemsReq.ItemDeleteDTO del : req.getDeletedItems()) {
                if (del.getItemId() == null) continue;
                String code = StringUtils.hasText(del.getCashflowTypeCode()) ? del.getCashflowTypeCode().toUpperCase() : null;
                if (code != null && itemsByCode.containsKey(code)) {
                    itemsByCode.get(code).removeIf(i -> del.getItemId().equals(i.getId()));
                } else {
                    for (List<CashflowForecastItemDTO> itemList : itemsByCode.values()) {
                        itemList.removeIf(i -> del.getItemId().equals(i.getId()));
                    }
                }
            }
        }

        // 4. Tính toán lại tổng tiền của từng detail (chỉ tính các item có status != 0) và lưu lại
        for (CashflowForecastDetail detail : details) {
            String code = detail.getCashflowTypeCode() != null ? detail.getCashflowTypeCode().toUpperCase() : null;
            if (code == null || !itemsByCode.containsKey(code)) continue;

            List<CashflowForecastItemDTO> currentItems = itemsByCode.get(code);
            detail.setSource(writeItemsJson(currentItems));
            detail.setUpdateBy(uid);
            detail.setModifiedDate(Instant.now());

            if (!StringUtils.hasText(detail.getOperation())) {
                detail.setForecastAmount(calculateDetailSum(currentItems));
            }
        }

        recalculateAndSyncAll(header, details, uid);
    }

    private CashflowForecastItemDTO buildItemFromRequest(Long cid, Long headerId, Instant defaultDate,
                                                          CashflowForecastDetail targetDetail,
                                                          AddForecastItemReq req) {
        return CashflowForecastItemDTO.builder()
                .id(ID_GENERATOR.incrementAndGet())
                .companyId(cid)
                .forecastHeaderId(headerId)
                .cashflowTypeId(targetDetail.getCashflowTypeId())
                .cashflowTypeCode(targetDetail.getCashflowTypeCode())
                .cashflowTypeName(targetDetail.getCashflowTypeName())
                .transactionTypeId(req.getTransactionTypeId())
                .transactionTypeCode(req.getTransactionTypeCode())
                .transactionTypeName(req.getTransactionTypeName())
                .forecastDate(req.getForecastDate() != null ? req.getForecastDate() : defaultDate)
                .documentNo(req.getDocumentNo())
                .source(StringUtils.hasText(req.getSource()) ? req.getSource() : "MANUAL")
                .refDocumentId(req.getRefDocumentId())
                .forecastingMethod(StringUtils.hasText(req.getForecastingMethod()) ? req.getForecastingMethod() : "MANUAL")
                .amount(req.getAmount() != null ? req.getAmount() : BigDecimal.ZERO)
                .description(req.getDescription())
                .status(1)
                .build();
    }

    private BigDecimal calculateDetailSum(List<CashflowForecastItemDTO> items) {
        return items.stream()
                .filter(i -> i.getStatus() == null || i.getStatus() != 0)
                .map(i -> i.getAmount() != null ? i.getAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private ForecastingMethod resolveForecastingMethod(CashflowTypeDTO cfType) {
        if (cfType == null) return null;
        return resolveForecastingMethod(cfType.getForecastingMethod(), cfType.getNature(), cfType.getCashflowTypeCode());
    }

    private ForecastingMethod resolveForecastingMethod(ForecastingMethod method, String nature, String code) {
        if (method != null) {
            return method;
        }
        if (StringUtils.hasText(nature)) {
            if ("inflow".equalsIgnoreCase(nature.trim())) {
                return ForecastingMethod.AR_DIRECT_DUE_DATE;
            } else if ("outflow".equalsIgnoreCase(nature.trim())) {
                return ForecastingMethod.AP_DIRECT_DUE_DATE;
            }
        }
        if (StringUtils.hasText(code)) {
            String upper = code.toUpperCase();
            if (upper.contains("INFLOW") || upper.contains("THU")) {
                return ForecastingMethod.AR_DIRECT_DUE_DATE;
            } else if (upper.contains("OUTFLOW") || upper.contains("CHI")) {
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
