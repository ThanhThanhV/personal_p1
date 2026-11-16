package com.xdp.erp.accounting.new_feature.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.model.ApTransHeader;
import com.xdp.erp.accounting.model.ArTransHeader;
import com.xdp.erp.accounting.model.GlTransHeader;
import com.xdp.erp.accounting.new_feature.constant.ApplicationConstant.ValidationCode;
import com.xdp.erp.accounting.new_feature.dto.*;
import com.xdp.erp.accounting.new_feature.dto.request.*;
import com.xdp.erp.accounting.new_feature.dto.response.SyncPastCashflowHistoryResponse;
import com.xdp.erp.accounting.new_feature.helper.CashflowBalanceResolver;
import com.xdp.erp.accounting.new_feature.model.*;
import com.xdp.erp.accounting.new_feature.provider.DocumentSearchCriteria;
import com.xdp.erp.accounting.new_feature.provider.ForecastDocumentSourceProvider;
import com.xdp.erp.accounting.new_feature.provider.ForecastDocumentSourceRegistry;
import com.xdp.erp.accounting.new_feature.repo.*;
import com.xdp.erp.accounting.new_feature.strategy.ForecastDataProviderStrategy;
import com.xdp.erp.accounting.new_feature.strategy.ForecastStrategyRegistry;
import com.xdp.erp.accounting.new_feature.utils.CashflowCommonUtils;
import com.xdp.erp.accounting.repo.ApTransHeaderRepo;
import com.xdp.erp.accounting.repo.ArTransHeaderRepo;
import com.xdp.erp.accounting.repo.GlTransDetailsRepo;
import com.xdp.erp.accounting.repo.GlTransHeaderRepo;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.erp.CashflowTypeDTO;
import com.xdp.md.sdk.dto.erp.FiscalYearDTO;
import com.xdp.md.sdk.dto.erp.PeriodDTO;
import com.xdp.md.sdk.enums.ForecastingMethod;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

@Service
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
    private final CashflowActualAmountService actualAmountService;

    private final ApTransHeaderRepo apTransHeaderRepo;
    private final ArTransHeaderRepo arTransHeaderRepo;
    private final GlTransHeaderRepo glTransHeaderRepo;
    private final TreasuryProfileRepo treasuryProfileRepo;
    private final TreasuryForecastRepo treasuryForecastRepo;
    private final TreasuryPaymentRepo treasuryPaymentRepo;
    private CashflowBalanceResolver cashflowBalanceResolver;
    private CashflowForecastHistoryService historyService;
    private CashflowForecastHistoryRepo historyRepo;

    public CashflowForecastService(CashflowForecastHeaderRepo headerRepo,
                                  CashflowForecastDetailRepo detailRepo,
                                  ForecastingIndicatorRepo indicatorRepo,
                                  GlTransDetailsRepo glTransDetailsRepo,
                                  ErpMdModuleService erpMdModuleService,
                                  ForecastStrategyRegistry strategyRegistry,
                                  ForecastDocumentSourceRegistry documentSourceRegistry,
                                  OperationExpressionEvaluator operationEvaluator,
                                  ObjectMapper objectMapper,
                                  CashflowActualAmountService actualAmountService) {
        this(headerRepo, detailRepo, indicatorRepo, glTransDetailsRepo, erpMdModuleService,
             strategyRegistry, documentSourceRegistry, operationEvaluator, objectMapper, actualAmountService,
             null, null, null, null, null, null, null);
    }

    @Autowired
    public CashflowForecastService(CashflowForecastHeaderRepo headerRepo,
                                  CashflowForecastDetailRepo detailRepo,
                                  ForecastingIndicatorRepo indicatorRepo,
                                  GlTransDetailsRepo glTransDetailsRepo,
                                  ErpMdModuleService erpMdModuleService,
                                  ForecastStrategyRegistry strategyRegistry,
                                  ForecastDocumentSourceRegistry documentSourceRegistry,
                                  OperationExpressionEvaluator operationEvaluator,
                                  ObjectMapper objectMapper,
                                  CashflowActualAmountService actualAmountService,
                                  @Autowired(required = false) ApTransHeaderRepo apTransHeaderRepo,
                                  @Autowired(required = false) ArTransHeaderRepo arTransHeaderRepo,
                                  @Autowired(required = false) GlTransHeaderRepo glTransHeaderRepo,
                                  @Autowired(required = false) TreasuryProfileRepo treasuryProfileRepo,
                                  @Autowired(required = false) TreasuryForecastRepo treasuryForecastRepo,
                                  @Autowired(required = false) TreasuryPaymentRepo treasuryPaymentRepo,
                                  @Autowired(required = false) CashflowForecastHistoryRepo historyRepo) {
        this.headerRepo = headerRepo;
        this.detailRepo = detailRepo;
        this.indicatorRepo = indicatorRepo;
        this.glTransDetailsRepo = glTransDetailsRepo;
        this.erpMdModuleService = erpMdModuleService;
        this.strategyRegistry = strategyRegistry;
        this.documentSourceRegistry = documentSourceRegistry;
        this.operationEvaluator = operationEvaluator;
        this.objectMapper = objectMapper;
        this.actualAmountService = actualAmountService;
        this.apTransHeaderRepo = apTransHeaderRepo;
        this.arTransHeaderRepo = arTransHeaderRepo;
        this.glTransHeaderRepo = glTransHeaderRepo;
        this.treasuryProfileRepo = treasuryProfileRepo;
        this.treasuryForecastRepo = treasuryForecastRepo;
        this.treasuryPaymentRepo = treasuryPaymentRepo;
        this.historyRepo = historyRepo;
        if (historyRepo != null) {
            this.historyService = new CashflowForecastHistoryService(historyRepo);
        }
    }

    public CashflowForecastHistoryService getHistoryService() {
        if (this.historyService != null) {
            return this.historyService;
        }
        if (this.historyRepo != null) {
            this.historyService = new CashflowForecastHistoryService(this.historyRepo);
            return this.historyService;
        }
        return null;
    }

    @Autowired(required = false)
    public void setHistoryService(CashflowForecastHistoryService historyService) {
        this.historyService = historyService;
    }

    @Autowired(required = false)
    public void setHistoryRepo(CashflowForecastHistoryRepo historyRepo) {
        this.historyRepo = historyRepo;
        if (this.historyService == null && historyRepo != null) {
            this.historyService = new CashflowForecastHistoryService(historyRepo);
        }
    }

    private CashflowBalanceResolver getCashflowBalanceResolver() {
        if (this.cashflowBalanceResolver != null) {
            return this.cashflowBalanceResolver;
        }
        return new CashflowBalanceResolver(this.erpMdModuleService, this.glTransDetailsRepo);
    }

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
                .bankOpeningBalance(req.getBankOpeningBalance())
                .cashOpeningBalance(req.getCashOpeningBalance())
                .investmentOpeningBalance(req.getInvestmentOpeningBalance())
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

        if (req != null) {
            Instant effectiveStart = req.getStartDate() != null ? req.getStartDate() : header.getStartDate();
            Instant effectiveEnd = req.getEndDate() != null ? req.getEndDate() : header.getEndDate();

            if (req.getStartDate() != null && req.getEndDate() != null && req.getStartDate().isAfter(req.getEndDate())) {
                throw new BusinessException(ValidationCode.cashflow_forecast_start_date_after_end_date);
            }
            if (effectiveStart != null && effectiveEnd != null && effectiveStart.isAfter(effectiveEnd)) {
                throw new BusinessException(ValidationCode.cashflow_forecast_start_date_after_end_date);
            }

            if (req.getStartDate() != null || req.getEndDate() != null) {
                List<FiscalYearDTO> fiscalYears = erpMdModuleService.getFiscalYearDTOs(cid, uid);
                boolean isInFiscalYear = !CollectionUtils.isEmpty(fiscalYears) && fiscalYears.stream()
                        .anyMatch(fy -> fy.getStartDate() != null && fy.getEndDate() != null
                                && !effectiveStart.isBefore(fy.getStartDate())
                                && !effectiveEnd.isAfter(fy.getEndDate()));

                if (!isInFiscalYear) {
                    throw new BusinessException(ValidationCode.cashflow_forecast_outside_fiscal_year);
                }
            }

            if (req.getForecastPeriod() != null) {
                if (!req.getForecastPeriod().equals(header.getForecastPeriod())
                        && headerRepo.existsByCompanyIdAndForecastPeriodAndStatus(cid, req.getForecastPeriod(), 1)) {
                    throw new BusinessException(ValidationCode.cashflow_forecast_period_already_exists);
                }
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
        // 1. Lấy thông tin kỳ dự báo
        CashflowForecastHeader header = headerRepo.findByIdAndCompanyIdAndStatus(headerId, cid, 1)
                .orElseThrow(() -> new BusinessException(ValidationCode.cashflow_forecast_not_found));

        Instant effectiveEndDate = header.getEndDate() != null
                ? DateTimeUtils.getEndOfDate(header.getEndDate())
                : null;

        // 2. Lưu trữ các items hiện có để bảo toàn các khoản nhập/điều chỉnh thủ công khi quét lại
        List<CashflowForecastDetail> existingDetails = detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(headerId, 1);
        Map<String, List<CashflowForecastItemDTO>> existingItemsByCode = new HashMap<>();
        for (CashflowForecastDetail d : existingDetails) {
            if (StringUtils.hasText(d.getCashflowTypeCode())) {
                existingItemsByCode.put(d.getCashflowTypeCode().trim().toUpperCase(), parseItemsJson(d.getSource()));
            }
        }
        // Xóa các ForecastDetail chứng từ cũ để quét lại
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
                    .parentId(cfType.getParentId())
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

                    Map<String, CashflowTypeDTO> cashflowTypeByCode = allCashflowTypes.stream()
                            .filter(c -> StringUtils.hasText(c.getCashflowTypeCode()))
                            .collect(Collectors.toMap(c -> c.getCashflowTypeCode().trim().toUpperCase(), c -> c, (a, b) -> a));

                    // Đồng bộ metadata (type, operation, parentId, nature...) cho các chỉ tiêu từ Master Data
                    Instant now = Instant.now();
                    for (ForecastingIndicator ind : indicators) {
                        if (Boolean.TRUE.equals(ind.getIsCustom())) {
                            continue;
                        }
                        CashflowTypeDTO matched = ind.getCashflowTypeId() != null
                                ? cashflowTypeMap.get(ind.getCashflowTypeId())
                                : null;
                        if (matched == null && StringUtils.hasText(ind.getCode())) {
                            matched = cashflowTypeByCode.get(ind.getCode().trim().toUpperCase());
                        }
                        if (matched != null) {
                            ind.setParentId(matched.getParentId());
                            ind.setType(matched.getType());
                            ind.setOperation(matched.getOperation());
                            ind.setNature(matched.getNature());
                            ind.setNatureName(matched.getNatureName());
                            ind.setCashflowTypeGroup(matched.getCashflowTypeGroup());
                            ind.setCashflowTypeGroupName(matched.getCashflowTypeGroupName());
                            ind.setCashflowTypeName(matched.getCashflowTypeName());
                            ind.setUpdateBy(uid);
                            ind.setModifiedDate(now);
                        }
                    }

                    // Đồng bộ các loại dòng tiền mới được thêm từ Master Data vào danh sách indicators của kỳ này
                    Set<Long> existingTypeIds = indicators.stream()
                            .map(ForecastingIndicator::getCashflowTypeId)
                            .filter(Objects::nonNull)
                            .collect(Collectors.toSet());
                    Set<String> existingCodes = indicators.stream()
                            .map(ForecastingIndicator::getCode)
                            .filter(StringUtils::hasText)
                            .map(String::toUpperCase)
                            .collect(Collectors.toSet());

                    List<ForecastingIndicator> newIndicators = new ArrayList<>();
                    for (CashflowTypeDTO cfType : allCashflowTypes) {
                        boolean alreadyExists = (cfType.getId() != null && existingTypeIds.contains(cfType.getId()))
                                || (cfType.getCashflowTypeCode() != null && existingCodes.contains(cfType.getCashflowTypeCode().toUpperCase()));
                        if (!alreadyExists) {
                            ForecastingIndicator newInd = ForecastingIndicator.builder()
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
                                    .parentId(cfType.getParentId())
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
                                    .build();
                            newIndicators.add(newInd);
                        }
                    }
                    if (!newIndicators.isEmpty()) {
                        indicatorRepo.saveAll(newIndicators);
                        indicators = new ArrayList<>(indicators);
                        indicators.addAll(newIndicators);
                        indicators.sort(Comparator.comparing(i -> i.getSort() != null ? i.getSort() : 999));
                    }
                }
            } catch (Exception ex) {
                log.debug("Get cashflow types for existing indicators error: {}", ex.getMessage());
            }
        }

        // 4. Quét và thu thập dữ liệu dự báo cho từng chỉ tiêu
        for (ForecastingIndicator indicator : indicators) {
            List<CashflowForecastItemDTO> itemDtos = new ArrayList<>();
            BigDecimal sumAmount = BigDecimal.ZERO;

            boolean isSummaryIndicator = "SUMMARY".equalsIgnoreCase(indicator.getType())
                    || StringUtils.hasText(indicator.getOperation());

            ForecastingMethod method = isSummaryIndicator
                    ? null
                    : resolveForecastingMethod(indicator.getForecastingMethod(), indicator.getNature(), indicator.getCode());

            if (ForecastingMethod.MANUAL.equals(method)) {
                // Chỉ tiêu có method là MANUAL: Nguồn là "MANUAL", không quét tự động từ chứng từ, cho phép nhập số tiền dự báo
                BigDecimal manualAmount = indicator.getForecastAmount() != null
                        ? indicator.getForecastAmount()
                        : (indicator.getCurrentValue() != null
                            ? indicator.getCurrentValue()
                            : (indicator.getTargetValue() != null ? indicator.getTargetValue() : BigDecimal.ZERO));

                List<CashflowForecastItemDTO> existingItems = parseItemsJson(indicator.getSource());
                if (!CollectionUtils.isEmpty(existingItems)) {
                    itemDtos = existingItems;
                    sumAmount = calculateDetailSum(existingItems);
                } else {
                    CashflowForecastItemDTO manualItem = CashflowForecastItemDTO.builder()
                            .id(ID_GENERATOR.incrementAndGet())
                            .companyId(cid)
                            .forecastHeaderId(headerId)
                            .cashflowTypeId(indicator.getCashflowTypeId())
                            .cashflowTypeCode(indicator.getCode())
                            .cashflowTypeName(indicator.getName())
                            .forecastDate(header.getStartDate())
                            .source("MANUAL")
                            .forecastingMethod("MANUAL")
                            .amount(manualAmount)
                            .description("Dự báo thủ công (MANUAL)")
                            .status(1)
                            .build();
                    itemDtos = new ArrayList<>(Collections.singletonList(manualItem));
                    sumAmount = manualAmount;
                }
            } else if (method != null) {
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

                    List<CashflowForecastItemDTO> scannedItems = strategyOpt.get().collectForecastItems(
                            cid, uid, header.getStartDate(), effectiveEndDate,
                            cfProxy
                    );
                    if (!CollectionUtils.isEmpty(scannedItems)) {
                        itemDtos.addAll(scannedItems);
                    }

                    // Bảo toàn các item thủ công mà người dùng đã thêm/chỉnh sửa từ trước nếu có
                    String codeKey = indicator.getCode() != null ? indicator.getCode().trim().toUpperCase() : null;
                    List<CashflowForecastItemDTO> prevItems = codeKey != null && existingItemsByCode.containsKey(codeKey)
                            ? existingItemsByCode.get(codeKey) : parseItemsJson(indicator.getSource());
                    if (!CollectionUtils.isEmpty(prevItems)) {
                        List<CashflowForecastItemDTO> manualItems = prevItems.stream()
                                .filter(it -> "MANUAL".equalsIgnoreCase(it.getSource()))
                                .collect(Collectors.toList());
                        for (CashflowForecastItemDTO m : manualItems) {
                            if (itemDtos.stream().noneMatch(it -> Objects.equals(it.getId(), m.getId()))) {
                                itemDtos.add(m);
                            }
                        }
                    }
                }

                for (CashflowForecastItemDTO itemDto : itemDtos) {
                    if (itemDto.getId() == null) {
                        itemDto.setId(ID_GENERATOR.incrementAndGet());
                    }
                    itemDto.setCompanyId(cid);
                    itemDto.setForecastHeaderId(headerId);
                    BigDecimal itemAmount = itemDto.getAmount();
                    if (itemAmount == null && itemDto.getOriginalAmount() != null && itemDto.getExchangeRate() != null) {
                        itemAmount = itemDto.getOriginalAmount().multiply(itemDto.getExchangeRate());
                        itemDto.setAmount(itemAmount);
                    }
                    if (itemAmount != null) {
                        sumAmount = sumAmount.add(itemAmount);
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
                    .cashflowTypeParentId(indicator.getParentId())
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

        // Tự động kiểm tra và loại bỏ các chứng từ đã được duyệt nhưng sau đó bị hủy khỏi dự báo dòng tiền
        cleanCancelledDocumentsFromDetails(cid, allDetails);

        if (actualAmountService != null) {
            actualAmountService.calculateActualAmountsForDetails(cid, allDetails);
        }

        evaluateFormulasAndSave(header, allDetails, indicators, uid);

        return getById(cid, headerId);
    }

    private void evaluateFormulasAndSave(CashflowForecastHeader header,
                                         List<CashflowForecastDetail> allDetails,
                                         List<ForecastingIndicator> indicators,
                                         String uid) {
        Long cid = header.getCompanyId();

        // 1. Map giá trị khởi tạo cho các chỉ tiêu lá và gom nhóm chỉ tiêu con theo parentId
        Map<String, BigDecimal> cashflowValues = new HashMap<>();
        Map<String, BigDecimal> actualValues = new HashMap<>();
        Map<Long, List<CashflowForecastDetail>> childrenByParentId = new HashMap<>();

        for (CashflowForecastDetail d : allDetails) {
            if ((d.getStatus() == null || d.getStatus() == 1) && d.getCashflowTypeParentId() != null) {
                childrenByParentId.computeIfAbsent(d.getCashflowTypeParentId(), k -> new ArrayList<>()).add(d);
            }
            if (StringUtils.hasText(d.getCashflowTypeCode())) {
                BigDecimal amt = d.getForecastAmount() != null ? d.getForecastAmount() : BigDecimal.ZERO;
                BigDecimal actAmt = d.getActualAmount() != null ? d.getActualAmount() : BigDecimal.ZERO;
                cashflowValues.put(d.getCashflowTypeCode(), amt);
                cashflowValues.put(d.getCashflowTypeCode().toUpperCase(), amt);
                actualValues.put(d.getCashflowTypeCode(), actAmt);
                actualValues.put(d.getCashflowTypeCode().toUpperCase(), actAmt);
            }
        }
        Set<Long> parentTypeIds = childrenByParentId.keySet();

        // 2. Tính toán đa lượt (multi-pass) chỉ trên các chỉ tiêu công thức SpEL hoặc tổng hợp cha-con
        List<CashflowForecastDetail> summaryDetails = allDetails.stream()
                .filter(d -> (d.getStatus() == null || d.getStatus() == 1)
                        && (StringUtils.hasText(d.getOperation())
                                || (d.getCashflowTypeId() != null && childrenByParentId.containsKey(d.getCashflowTypeId()))))
                .collect(Collectors.toList());

        int maxPasses = summaryDetails.size();
        for (int pass = 0; pass < maxPasses; pass++) {
            boolean changed = false;
            for (CashflowForecastDetail d : summaryDetails) {
                BigDecimal computed;
                BigDecimal computedAct;

                if (StringUtils.hasText(d.getOperation())) {
                    computed = operationEvaluator.evaluate(d.getOperation(), cashflowValues);
                    computedAct = operationEvaluator.evaluate(d.getOperation(), actualValues);
                } else {
                    BigDecimal sumF = BigDecimal.ZERO;
                    BigDecimal sumA = BigDecimal.ZERO;
                    for (CashflowForecastDetail child : childrenByParentId.getOrDefault(d.getCashflowTypeId(), Collections.emptyList())) {
                        sumF = sumF.add(child.getForecastAmount() != null ? child.getForecastAmount() : BigDecimal.ZERO);
                        sumA = sumA.add(child.getActualAmount() != null ? child.getActualAmount() : BigDecimal.ZERO);
                    }
                    computed = sumF;
                    computedAct = sumA;
                }

                BigDecimal prevF = d.getForecastAmount() != null ? d.getForecastAmount() : BigDecimal.ZERO;
                BigDecimal prevA = d.getActualAmount() != null ? d.getActualAmount() : BigDecimal.ZERO;
                if (computed.compareTo(prevF) != 0 || computedAct.compareTo(prevA) != 0) {
                    changed = true;
                }
                d.setForecastAmount(computed);
                d.setActualAmount(computedAct);
                if (StringUtils.hasText(d.getCashflowTypeCode())) {
                    cashflowValues.put(d.getCashflowTypeCode(), computed);
                    cashflowValues.put(d.getCashflowTypeCode().toUpperCase(), computed);
                    actualValues.put(d.getCashflowTypeCode(), computedAct);
                    actualValues.put(d.getCashflowTypeCode().toUpperCase(), computedAct);
                }
            }
            if (!changed) {
                break;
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
        BigDecimal totalInflow = sumDetailByNature(allDetails, "inflow", parentTypeIds, CashflowForecastDetail::getForecastAmount);
        BigDecimal totalOutflow = sumDetailByNature(allDetails, "outflow", parentTypeIds, CashflowForecastDetail::getForecastAmount);

        // Xác định lại OpeningBalance phân rã theo 3 loại tiền (Tiền mặt, Tiền gửi NH, Kỳ phiếu / TGTK dưới 1 tháng)
        CashBalanceBreakdownDTO openingBreakdown;
        if (header.getOpeningBalance() == null || header.getOpeningBalance().compareTo(BigDecimal.ZERO) == 0) {
            openingBreakdown = resolveOpeningBalanceBreakdown(cid, uid, header.getStartDate(), null);
            header.setOpeningBalance(openingBreakdown.getTotalAmount());
        } else {
            Optional<CashflowForecastHeader> prevPeriod = headerRepo
                    .findFirstByCompanyIdAndStatusAndStartDateLessThanOrderByStartDateDesc(cid, 1, header.getStartDate());
            if (prevPeriod.isPresent() && prevPeriod.get().getClosingBalance() != null && prevPeriod.get().getClosingBalance().compareTo(BigDecimal.ZERO) != 0) {
                openingBreakdown = resolveOpeningBalanceBreakdown(cid, uid, header.getStartDate(), prevPeriod.get().getClosingBalance());
                header.setOpeningBalance(openingBreakdown.getTotalAmount());
            } else {
                openingBreakdown = resolveOpeningBalanceBreakdown(cid, uid, header.getStartDate(), header.getOpeningBalance());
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

        // Lưu / Cập nhật Snapshot ma trận vào bảng cashflow_forecast_history
        saveSnapshotForPeriod(cid, uid, header, openingBreakdown, allDetails, totalInflow, totalOutflow, net, closing);

        // Đẩy xuôi dòng (Forward Roll-Forward) sang kỳ kế tiếp nếu kỳ kế tiếp đã tồn tại
        syncOpeningBalanceToNextPeriod(cid, header);
    }

    /**
     * Tự động kiểm tra trạng thái thực tế của các chứng từ gốc liên kết với các items trong bảng dự báo dòng tiền.
     * Nếu chứng từ gốc đã được duyệt nhưng sau đó bị hủy (cancelStatus != 0, status == 0, state == 'CANCELLED', v.v.),
     * loại bỏ hoàn toàn khỏi danh sách chi tiết của chỉ tiêu dự báo và cập nhật lại số tiền dự báo.
     */
    @Transactional
    public boolean cleanCancelledDocumentsFromDetails(Long companyId, List<CashflowForecastDetail> details) {
        if (CollectionUtils.isEmpty(details)) {
            return false;
        }

        Set<Long> apIds = new HashSet<>();
        Set<Long> arIds = new HashSet<>();
        Set<Long> glIds = new HashSet<>();
        Set<Long> tfForecastIds = new HashSet<>();
        Set<Long> tpProfileIds = new HashSet<>();
        Set<Long> tpPaymentIds = new HashSet<>();

        for (CashflowForecastDetail detail : details) {
            List<CashflowForecastItemDTO> items = parseItemsJson(detail.getSource());
            if (CollectionUtils.isEmpty(items)) continue;

            for (CashflowForecastItemDTO item : items) {
                String src = item.getSource() != null ? item.getSource().trim().toUpperCase() : "";
                String refIdStr = item.getRefDocumentId() != null ? item.getRefDocumentId().trim() : null;
                if (!StringUtils.hasText(refIdStr)) continue;

                try {
                    if ("AP".equals(src) || "VENDOR_INVOICE".equals(src)) {
                        apIds.add(Long.valueOf(refIdStr));
                    } else if ("AR".equals(src) || "CUSTOMER_INVOICE".equals(src)) {
                        arIds.add(Long.valueOf(refIdStr));
                    } else if ("GL".equals(src)) {
                        glIds.add(Long.valueOf(refIdStr));
                    } else if (src.contains("SCHEDULE")) {
                        tfForecastIds.add(Long.valueOf(refIdStr));
                    } else if (refIdStr.startsWith("DISB_")) {
                        tpProfileIds.add(Long.valueOf(refIdStr.substring(5).trim()));
                    } else if ("LOAN".equals(src) || "LENDING".equals(src) || "TREASURY".equals(src)) {
                        if (refIdStr.matches("\\d+")) {
                            tpPaymentIds.add(Long.valueOf(refIdStr));
                        }
                    }
                } catch (NumberFormatException ignored) {
                }
            }
        }

        Map<Long, ApTransHeader> apMap = Collections.emptyMap();
        if (!apIds.isEmpty() && apTransHeaderRepo != null) {
            try {
                apMap = apTransHeaderRepo.findAllById(apIds).stream().collect(Collectors.toMap(ApTransHeader::getId, a -> a, (a, b) -> a));
            } catch (Exception ex) {
                log.warn("Query AP headers for cancel check error: {}", ex.getMessage());
            }
        }

        Map<Long, ArTransHeader> arMap = Collections.emptyMap();
        if (!arIds.isEmpty() && arTransHeaderRepo != null) {
            try {
                arMap = arTransHeaderRepo.findAllById(arIds).stream().collect(Collectors.toMap(ArTransHeader::getId, a -> a, (a, b) -> a));
            } catch (Exception ex) {
                log.warn("Query AR headers for cancel check error: {}", ex.getMessage());
            }
        }

        Map<Long, GlTransHeader> glMap = Collections.emptyMap();
        if (!glIds.isEmpty() && glTransHeaderRepo != null) {
            try {
                glMap = glTransHeaderRepo.findAllById(glIds).stream().collect(Collectors.toMap(GlTransHeader::getId, a -> a, (a, b) -> a));
            } catch (Exception ex) {
                log.warn("Query GL headers for cancel check error: {}", ex.getMessage());
            }
        }

        Map<Long, TreasuryForecast> tfMap = Collections.emptyMap();
        if (!tfForecastIds.isEmpty() && treasuryForecastRepo != null) {
            try {
                tfMap = treasuryForecastRepo.findAllById(tfForecastIds).stream().collect(Collectors.toMap(TreasuryForecast::getId, a -> a, (a, b) -> a));
                Set<Long> parentProfileIds = tfMap.values().stream()
                        .map(TreasuryForecast::getTreasuryProfileId)
                        .filter(Objects::nonNull)
                        .collect(Collectors.toSet());
                tpProfileIds.addAll(parentProfileIds);
            } catch (Exception ex) {
                log.warn("Query Treasury forecasts for cancel check error: {}", ex.getMessage());
            }
        }

        Map<Long, TreasuryProfile> tpMap = Collections.emptyMap();
        if (!tpProfileIds.isEmpty() && treasuryProfileRepo != null) {
            try {
                tpMap = treasuryProfileRepo.findAllById(tpProfileIds).stream().collect(Collectors.toMap(TreasuryProfile::getId, a -> a, (a, b) -> a));
            } catch (Exception ex) {
                log.warn("Query Treasury profiles for cancel check error: {}", ex.getMessage());
            }
        }

        Map<Long, TreasuryPayment> payMap = Collections.emptyMap();
        if (!tpPaymentIds.isEmpty() && treasuryPaymentRepo != null) {
            try {
                payMap = treasuryPaymentRepo.findAllById(tpPaymentIds).stream().collect(Collectors.toMap(TreasuryPayment::getId, a -> a, (a, b) -> a));
            } catch (Exception ex) {
                log.warn("Query Treasury payments for cancel check error: {}", ex.getMessage());
            }
        }

        boolean anyRemoved = false;

        for (CashflowForecastDetail detail : details) {
            List<CashflowForecastItemDTO> items = parseItemsJson(detail.getSource());
            if (CollectionUtils.isEmpty(items)) continue;

            int originalSize = items.size();
            Map<Long, ApTransHeader> finalApMap = apMap;
            Map<Long, ArTransHeader> finalArMap = arMap;
            Map<Long, GlTransHeader> finalGlMap = glMap;
            Map<Long, TreasuryForecast> finalTfMap = tfMap;
            Map<Long, TreasuryProfile> finalTpMap = tpMap;
            Map<Long, TreasuryPayment> finalPayMap = payMap;

            items.removeIf(item -> isItemDocumentCancelled(item, finalApMap, finalArMap, finalGlMap, finalTfMap, finalTpMap, finalPayMap));

            if (items.size() != originalSize) {
                anyRemoved = true;
                detail.setSource(writeItemsJson(items));
                if (!StringUtils.hasText(detail.getOperation())) {
                    detail.setForecastAmount(calculateDetailSum(items));
                }
            }
        }

        return anyRemoved;
    }

    private boolean isItemDocumentCancelled(CashflowForecastItemDTO item,
                                           Map<Long, ApTransHeader> apMap,
                                           Map<Long, ArTransHeader> arMap,
                                           Map<Long, GlTransHeader> glMap,
                                           Map<Long, TreasuryForecast> tfMap,
                                           Map<Long, TreasuryProfile> tpMap,
                                           Map<Long, TreasuryPayment> payMap) {
        if (item == null) return false;
        String src = item.getSource() != null ? item.getSource().trim().toUpperCase() : "";

        String refIdStr = item.getRefDocumentId() != null ? item.getRefDocumentId().trim() : null;
        if (!StringUtils.hasText(refIdStr)) {
            return false;
        }

        try {
            if ("AP".equals(src) || "VENDOR_INVOICE".equals(src)) {
                if (apTransHeaderRepo != null) {
                    ApTransHeader ap = apMap.get(Long.valueOf(refIdStr));
                    return ap != null && !CashflowCommonUtils.isApprovedAp(ap);
                }
            } else if ("AR".equals(src) || "CUSTOMER_INVOICE".equals(src)) {
                if (arTransHeaderRepo != null) {
                    ArTransHeader ar = arMap.get(Long.valueOf(refIdStr));
                    return ar != null && !CashflowCommonUtils.isApprovedAr(ar);
                }
            } else if ("GL".equals(src)) {
                if (glTransHeaderRepo != null) {
                    GlTransHeader gl = glMap.get(Long.valueOf(refIdStr));
                    return gl != null && !CashflowCommonUtils.isApprovedGl(gl);
                }
            } else if (src.contains("SCHEDULE")) {
                if (treasuryForecastRepo != null) {
                    TreasuryForecast tf = tfMap.get(Long.valueOf(refIdStr));
                    if (tf != null && !CashflowCommonUtils.isApprovedTreasuryForecast(tf)) {
                        return true;
                    }
                    if (tf != null && tf.getTreasuryProfileId() != null) {
                        TreasuryProfile p = tpMap.get(tf.getTreasuryProfileId());
                        return p != null && !CashflowCommonUtils.isApprovedTreasuryProfile(p);
                    }
                }
            } else if (refIdStr.startsWith("DISB_")) {
                if (treasuryProfileRepo != null) {
                    TreasuryProfile tp = tpMap.get(Long.valueOf(refIdStr.substring(5).trim()));
                    return tp != null && !CashflowCommonUtils.isApprovedTreasuryProfile(tp);
                }
            } else if ("LOAN".equals(src) || "LENDING".equals(src) || "TREASURY".equals(src)) {
                if (treasuryPaymentRepo != null && refIdStr.matches("\\d+")) {
                    TreasuryPayment pay = payMap.get(Long.valueOf(refIdStr));
                    return pay != null && !CashflowCommonUtils.isApprovedTreasury(pay);
                }
            }
        } catch (Exception ex) {
            log.warn("Check cancelled document for item [{}] error: {}", item.getDocumentNo(), ex.getMessage());
        }
        return false;
    }

    private void recalculateAndSyncAll(CashflowForecastHeader header, List<CashflowForecastDetail> allDetails, String uid) {
        cleanCancelledDocumentsFromDetails(header.getCompanyId(), allDetails);

        if (actualAmountService != null && !CollectionUtils.isEmpty(allDetails)) {
            actualAmountService.calculateActualAmountsForDetails(header.getCompanyId(), allDetails);
        }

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

    @Transactional
    public CashflowForecastHeaderDTO syncActualAmounts(Long cid, String uid, Long headerId) {
        CashflowForecastHeader header = headerRepo.findByIdAndCompanyIdAndStatus(headerId, cid, 1)
                .orElseThrow(() -> new BusinessException(ValidationCode.cashflow_forecast_not_found));
        List<CashflowForecastDetail> details = detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(headerId, 1);
        if (!CollectionUtils.isEmpty(details)) {
            cleanCancelledDocumentsFromDetails(cid, details);
            if (actualAmountService != null) {
                actualAmountService.calculateActualAmountsForDetails(cid, details);
            }
            List<ForecastingIndicator> indicators = indicatorRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(headerId, 1);
            evaluateFormulasAndSave(header, details, indicators != null ? indicators : Collections.emptyList(), uid);

            Set<Long> parentTypeIds = collectParentTypeIds(details);
            BigDecimal totalInflow = sumDetailByNature(details, "inflow", parentTypeIds, CashflowForecastDetail::getForecastAmount);
            BigDecimal totalOutflow = sumDetailByNature(details, "outflow", parentTypeIds, CashflowForecastDetail::getForecastAmount);

            BigDecimal net = totalInflow.subtract(totalOutflow);
            BigDecimal opening = header.getOpeningBalance() != null ? header.getOpeningBalance() : BigDecimal.ZERO;
            BigDecimal closing = opening.add(net);
            CashBalanceBreakdownDTO openingBreakdown = resolveOpeningBalanceBreakdown(cid, uid, header.getStartDate(), opening);
            saveSnapshotForPeriod(cid, uid, header, openingBreakdown, details, totalInflow, totalOutflow, net, closing);
        }
        return getById(cid, headerId);
    }

    @Transactional(noRollbackFor = Exception.class)
    public void syncAllActiveForecastActualAmounts() {
        log.info("Starting syncAllActiveForecastActualAmounts scheduled job (syncing forecast and actual amounts)...");
        try {
            List<CashflowForecastHeader> activeHeaders = headerRepo.findByStatus(1);
            if (CollectionUtils.isEmpty(activeHeaders)) {
                log.info("No active cashflow forecast headers found to sync.");
                return;
            }
            int successCount = 0;
            for (CashflowForecastHeader h : activeHeaders) {
                try {
                    generateForecast(h.getCompanyId(), "system-cron", h.getId());
                    successCount++;
                } catch (Exception ex) {
                    log.warn("Failed to generate full forecast for header [{}], cid [{}]: {}. Falling back to actual sync...",
                            h.getId(), h.getCompanyId(), ex.getMessage());
                    try {
                        syncActualAmounts(h.getCompanyId(), "system-cron", h.getId());
                        successCount++;
                    } catch (Exception innerEx) {
                        log.warn("Failed to sync actual amount for header [{}], cid [{}]: {}",
                                h.getId(), h.getCompanyId(), innerEx.getMessage());
                    }
                }
            }
            log.info("Completed syncAllActiveForecastActualAmounts: successfully synced {}/{} headers", successCount, activeHeaders.size());
        } catch (Exception ex) {
            log.error("Error executing syncAllActiveForecastActualAmounts: {}", ex.getMessage(), ex);
        }
    }

    /**
     * Tìm ngày chứng từ sớm nhất đã được duyệt trong hệ thống (AR, AP, GL) của công ty
     */
    public Instant findEarliestApprovedDocumentDate(Long cid) {
        List<Instant> candidates = new ArrayList<>();
        if (arTransHeaderRepo != null) {
            try {
                List<ArTransHeader> ars = arTransHeaderRepo.findApprovedInvoicesForForecast(cid, null, null);
                if (!CollectionUtils.isEmpty(ars)) {
                    ArTransHeader ar = ars.get(0);
                    Instant d = ar.getPostingDate() != null ? ar.getPostingDate() : (ar.getDocDate() != null ? ar.getDocDate() : ar.getCreateDate());
                    if (d != null) candidates.add(d);
                }
            } catch (Exception ex) {
                log.debug("Get earliest AR document date error: {}", ex.getMessage());
            }
        }
        if (apTransHeaderRepo != null) {
            try {
                List<ApTransHeader> aps = apTransHeaderRepo.findApprovedInvoicesForForecast(cid, null, null);
                if (!CollectionUtils.isEmpty(aps)) {
                    ApTransHeader ap = aps.get(0);
                    Instant d = ap.getPostingDate() != null ? ap.getPostingDate() : (ap.getDocDate() != null ? ap.getDocDate() : ap.getCreateDate());
                    if (d != null) candidates.add(d);
                }
            } catch (Exception ex) {
                log.debug("Get earliest AP document date error: {}", ex.getMessage());
            }
        }
        if (glTransHeaderRepo != null) {
            try {
                List<GlTransHeader> gls = glTransHeaderRepo.findApprovedGlTransactionsForForecast(cid, null, null);
                if (!CollectionUtils.isEmpty(gls)) {
                    GlTransHeader gl = gls.get(0);
                    Instant d = gl.getPostingDate() != null ? gl.getPostingDate() : (gl.getDocDate() != null ? gl.getDocDate() : gl.getCreateDate());
                    if (d != null) candidates.add(d);
                }
            } catch (Exception ex) {
                log.debug("Get earliest GL document date error: {}", ex.getMessage());
            }
        }
        return candidates.stream().min(Instant::compareTo).orElse(null);
    }

    /**
     * Đồng bộ / Quét và tạo snapshot các kỳ trong quá khứ lưu vào bảng cashflow_forecast_history:
     * - Quét tuần tự từ hóa đơn/chứng từ sớm nhất đến trước kỳ báo cáo (hoặc theo dải fromDate - toDate).
     * - Tồn đầu tháng sau kế thừa từ Tồn cuối tháng trước.
     * - Tồn cuối tháng = Tồn đầu + Thu - Chi (phân rã 111, 112, 128).
     */
    @Transactional(noRollbackFor = Exception.class)
    public SyncPastCashflowHistoryResponse syncPastHistory(Long cid, String uid, SyncPastCashflowHistoryRequest req) {
        log.info("Starting syncPastHistory for cid={}, uid={}, req={}", cid, uid, req);

        YearMonth startYm = req != null ? CashflowCommonUtils.parseYearMonthSafely(req.getFromDate()) : null;
        if (startYm == null) {
            Instant earliestDate = findEarliestApprovedDocumentDate(cid);
            startYm = earliestDate != null
                    ? YearMonth.from(earliestDate.atZone(CashflowCommonUtils.VN_ZONE))
                    : YearMonth.now(CashflowCommonUtils.VN_ZONE).minusMonths(12);
        }

        YearMonth endYm = req != null ? CashflowCommonUtils.parseYearMonthSafely(req.getToDate()) : null;
        if (endYm == null) {
            endYm = YearMonth.now(CashflowCommonUtils.VN_ZONE).minusMonths(1);
        }

        if (startYm.isAfter(endYm)) {
            YearMonth temp = startYm;
            startYm = endYm;
            endYm = temp;
        }

        boolean dryRun = req != null && Boolean.TRUE.equals(req.getDryRun());
        List<String> syncedPeriods = new ArrayList<>();
        int successCount = 0;

        YearMonth curr = startYm;
        while (!curr.isAfter(endYm)) {
            String pStr = String.format("%02d/%04d", curr.getMonthValue(), curr.getYear());
            syncedPeriods.add(pStr);

            if (!dryRun) {
                try {
                    syncSinglePastMonth(cid, uid, curr);
                    successCount++;
                } catch (Exception ex) {
                    log.error("Failed to sync past snapshot for cid={}, period {}: {}", cid, pStr, ex.getMessage(), ex);
                }
            }
            curr = curr.plusMonths(1);
        }

        if (dryRun) {
            successCount = syncedPeriods.size();
        }

        String msg = dryRun
                ? String.format("Chạy thử thành công. Có %d kỳ cần đồng bộ từ %02d/%04d đến %02d/%04d.",
                syncedPeriods.size(), startYm.getMonthValue(), startYm.getYear(), endYm.getMonthValue(), endYm.getYear())
                : String.format("Đồng bộ thành công %d/%d kỳ snapshot từ %02d/%04d đến %02d/%04d.",
                successCount, syncedPeriods.size(), startYm.getMonthValue(), startYm.getYear(), endYm.getMonthValue(), endYm.getYear());

        return SyncPastCashflowHistoryResponse.builder()
                .totalPeriods(syncedPeriods.size())
                .successCount(successCount)
                .fromPeriod(String.format("%02d/%04d", startYm.getMonthValue(), startYm.getYear()))
                .toPeriod(String.format("%02d/%04d", endYm.getMonthValue(), endYm.getYear()))
                .syncedPeriods(syncedPeriods)
                .message(msg)
                .build();
    }

    private void syncSinglePastMonth(Long cid, String uid, YearMonth ym) {
        Instant monthStart = CashflowCommonUtils.toMonthStartInstant(ym);
        Instant monthEnd = CashflowCommonUtils.toMonthEndInstant(ym);

        // 1. Nếu tháng này đã có Header dự báo -> gọi syncActualAmounts
        List<CashflowForecastHeader> headers = headerRepo.findHeadersInDateRange(cid, monthStart, monthEnd);
        if (!CollectionUtils.isEmpty(headers)) {
            CashflowForecastHeader h = headers.get(0);
            syncActualAmounts(cid, uid, h.getId());
            return;
        }

        // 2. Chưa có Header dự báo -> Tự động sinh snapshot lưu trực tiếp vào cashflow_forecast_history
        CashflowForecastHistoryService histSvc = getHistoryService();
        if (histSvc == null) return;

        // Xác định số dư đầu kỳ phân rã: kế thừa từ tháng trước nếu có
        CashBalanceBreakdownDTO openingBreakdown;
        YearMonth prevYm = ym.minusMonths(1);
        List<CashflowForecastHistory> prevRows = histSvc.getActiveHistoryByMonth(cid, prevYm.getYear(), prevYm.getMonthValue());
        Map<String, CashflowForecastHistory> prevMap = !CollectionUtils.isEmpty(prevRows)
                ? prevRows.stream().filter(h -> StringUtils.hasText(h.getRowKey())).collect(Collectors.toMap(h -> h.getRowKey().trim().toUpperCase(), h -> h, (a, b) -> a))
                : Collections.emptyMap();

        if (prevMap.containsKey("CLOSING_BALANCE")) {
            openingBreakdown = CashflowCommonUtils.extractActualBalanceBreakdown(prevMap, "CLOSING");
        } else {
            openingBreakdown = resolveOpeningBalanceBreakdown(cid, uid, monthStart, null);
        }

        // Tính phát sinh thực tế trực tiếp từ chứng từ trong tháng
        Map<Long, BigDecimal> directActuals = actualAmountService != null
                ? actualAmountService.calculateDirectActualAmounts(cid, monthStart, monthEnd)
                : Collections.emptyMap();

        List<CashflowTypeDTO> allCashflowTypes = fetchCashflowTypes(cid, uid);

        // Tính giá trị cho các chỉ tiêu tổng hợp (operation SpEL hoặc cây cha-con parentId)
        Map<Long, BigDecimal> pastActualById = new HashMap<>(directActuals);
        Map<String, BigDecimal> pastActualByCode = new HashMap<>();
        Set<Long> pastParentIds = new HashSet<>();
        for (CashflowTypeDTO c : allCashflowTypes) {
            if (c.getParentId() != null) {
                pastParentIds.add(c.getParentId());
            }
            if (c.getId() != null && StringUtils.hasText(c.getCashflowTypeCode())) {
                pastActualByCode.put(c.getCashflowTypeCode().trim().toUpperCase(), pastActualById.getOrDefault(c.getId(), BigDecimal.ZERO));
            }
        }
        OperationExpressionEvaluator.evaluateTypeFormulas(allCashflowTypes, pastActualById, pastActualByCode, operationEvaluator);

        BigDecimal totalActualInflow = BigDecimal.ZERO;
        BigDecimal totalActualOutflow = BigDecimal.ZERO;

        for (CashflowTypeDTO c : allCashflowTypes) {
            boolean isSummary = StringUtils.hasText(c.getOperation())
                    || "SUMMARY".equalsIgnoreCase(c.getType())
                    || (c.getId() != null && pastParentIds.contains(c.getId()));
            if (isSummary) {
                continue;
            }
            BigDecimal actAmt = pastActualById.getOrDefault(c.getId(), BigDecimal.ZERO);
            String nat = c.getNature() != null ? c.getNature().toLowerCase() : "";
            if ("inflow".equalsIgnoreCase(nat)) {
                totalActualInflow = totalActualInflow.add(actAmt);
            } else if ("outflow".equalsIgnoreCase(nat)) {
                totalActualOutflow = totalActualOutflow.add(actAmt);
            }
        }

        BigDecimal netActual = totalActualInflow.subtract(totalActualOutflow);
        BigDecimal closingActual = openingBreakdown.getTotalAmount().add(netActual);

        PeriodDTO period = erpMdModuleService != null ? erpMdModuleService.getPeriodByDate(cid, uid, monthStart) : null;
        Long periodId = period != null ? period.getId() : (long) (ym.getYear() * 100 + ym.getMonthValue());

        List<CashflowForecastHistory> snapshots = new ArrayList<>();

        // 1. Số dư đầu kỳ
        appendBalanceSnapshotRows(snapshots, cid, periodId, ym.getMonthValue(), ym.getYear(), null, 1, openingBreakdown, closingActual, closingActual);

        // 2. Dòng tiền thu (Tổng)
        snapshots.add(CashflowForecastHistory.builder()
                .companyId(cid).periodId(periodId).month(ym.getMonthValue()).year(ym.getYear())
                .rowKey("INFLOW_TOTAL").displayName("DÒNG TIỀN THU").nature("inflow")
                .level(1).isBold(true).isGroup(true).sort(20)
                .forecastAmount(totalActualInflow).actualAmount(totalActualInflow)
                .variance(BigDecimal.ZERO).isClosed(1).status(1).build());

        // Chi tiết loại dòng tiền
        int sortIdx = 30;
        for (CashflowTypeDTO c : allCashflowTypes) {
            BigDecimal actAmt = pastActualById.getOrDefault(c.getId(), BigDecimal.ZERO);
            String nat = c.getNature() != null ? c.getNature().toLowerCase() : "";
            String rKey = StringUtils.hasText(c.getCashflowTypeCode()) ? "CF_" + c.getCashflowTypeCode().trim().toUpperCase() : "DETAIL_" + c.getId();
            snapshots.add(CashflowForecastHistory.builder()
                    .companyId(cid).periodId(periodId).month(ym.getMonthValue()).year(ym.getYear())
                    .rowKey(rKey).displayName(c.getCashflowTypeName())
                    .cashflowTypeId(c.getId()).cashflowTypeCode(c.getCashflowTypeCode())
                    .nature(nat).cashflowTypeGroup(c.getCashflowTypeGroup()).cashflowTypeGroupName(c.getCashflowTypeGroupName())
                    .level(3).isBold(false).isGroup(false).sort(sortIdx++)
                    .forecastAmount(BigDecimal.ZERO).actualAmount(actAmt)
                    .variance(actAmt).isClosed(1).status(1).build());
        }

        // 3. Dòng tiền chi (Tổng)
        snapshots.add(CashflowForecastHistory.builder()
                .companyId(cid).periodId(periodId).month(ym.getMonthValue()).year(ym.getYear())
                .rowKey("OUTFLOW_TOTAL").displayName("DÒNG TIỀN CHI").nature("outflow")
                .level(1).isBold(true).isGroup(true).sort(80)
                .forecastAmount(totalActualOutflow).actualAmount(totalActualOutflow)
                .variance(BigDecimal.ZERO).isClosed(1).status(1).build());

        // 4. Dòng tiền trong kỳ
        snapshots.add(CashflowForecastHistory.builder()
                .companyId(cid).periodId(periodId).month(ym.getMonthValue()).year(ym.getYear())
                .rowKey("NET_CASHFLOW").displayName("DÒNG TIỀN TRONG KỲ").nature("net_cashflow")
                .level(1).isBold(true).isGroup(false).sort(90)
                .forecastAmount(netActual).actualAmount(netActual)
                .variance(BigDecimal.ZERO).isClosed(1).status(1).build());

        // 5. Số dư cuối kỳ
        appendClosingSnapshotRows(snapshots, cid, periodId, ym.getMonthValue(), ym.getYear(), null, 1, openingBreakdown, netActual, netActual, closingActual, closingActual);

        histSvc.saveSnapshotsForPastMonth(cid, ym.getYear(), ym.getMonthValue(), snapshots);
        log.info("Synthesized and saved {} snapshot rows for past month {}/{}", snapshots.size(), ym.getMonthValue(), ym.getYear());
    }

    private List<CashflowTypeDTO> fetchCashflowTypes(Long cid, String uid) {
        if (erpMdModuleService == null) return Collections.emptyList();
        try {
            List<CashflowTypeDTO> list = erpMdModuleService.getAllCashflowTypes(cid, uid);
            return list != null ? list : Collections.emptyList();
        } catch (Exception ex) {
            log.warn("Fetch cashflow types error: {}", ex.getMessage());
            return Collections.emptyList();
        }
    }

    private void appendBalanceSnapshotRows(List<CashflowForecastHistory> list,
                                           Long cid, Long periodId, Integer month, Integer year,
                                           Long headerId, Integer isClosed,
                                           CashBalanceBreakdownDTO opening,
                                           BigDecimal closingF, BigDecimal closingA) {
        BigDecimal openTotal = opening != null && opening.getTotalAmount() != null ? opening.getTotalAmount() : BigDecimal.ZERO;
        BigDecimal openCash = opening != null && opening.getCashAmount() != null ? opening.getCashAmount() : BigDecimal.ZERO;
        BigDecimal openBank = opening != null && opening.getBankAmount() != null ? opening.getBankAmount() : BigDecimal.ZERO;
        BigDecimal openDeposit = opening != null && opening.getDepositAmount() != null ? opening.getDepositAmount() : BigDecimal.ZERO;

        list.add(CashflowForecastHistory.builder()
                .companyId(cid).periodId(periodId).month(month).year(year).forecastHeaderId(headerId)
                .rowKey("OPENING_BALANCE").displayName("SỐ DƯ TIỀN ĐẦU KỲ").nature("opening_balance")
                .level(1).isBold(true).isGroup(true).sort(10)
                .forecastAmount(openTotal).actualAmount(openTotal).variance(BigDecimal.ZERO)
                .openForecastBalance(openTotal).openActualBalance(openTotal)
                .closeForecastBalance(closingF).closeActualBalance(closingA).isClosed(isClosed).status(1).build());
        list.add(buildSubBalanceSnapshotRow(cid, periodId, month, year, headerId, isClosed,
                "OPENING_CASH", "1.1. Tiền mặt", "opening_balance", 11, openCash, openCash));
        list.add(buildSubBalanceSnapshotRow(cid, periodId, month, year, headerId, isClosed,
                "OPENING_BANK", "1.2. Tiền gửi ngân hàng", "opening_balance", 12, openBank, openBank));
        list.add(buildSubBalanceSnapshotRow(cid, periodId, month, year, headerId, isClosed,
                "OPENING_DEPOSIT", "1.3. Kỳ phiếu / TGTK dưới 1 tháng", "opening_balance", 13, openDeposit, openDeposit));
    }

    private void appendClosingSnapshotRows(List<CashflowForecastHistory> list,
                                           Long cid, Long periodId, Integer month, Integer year,
                                           Long headerId, Integer isClosed,
                                           CashBalanceBreakdownDTO opening,
                                           BigDecimal netF, BigDecimal netA,
                                           BigDecimal closingF, BigDecimal closingA) {
        BigDecimal openTotal = opening != null && opening.getTotalAmount() != null ? opening.getTotalAmount() : BigDecimal.ZERO;
        BigDecimal openCash = opening != null && opening.getCashAmount() != null ? opening.getCashAmount() : BigDecimal.ZERO;
        BigDecimal openBank = opening != null && opening.getBankAmount() != null ? opening.getBankAmount() : BigDecimal.ZERO;
        BigDecimal openDeposit = opening != null && opening.getDepositAmount() != null ? opening.getDepositAmount() : BigDecimal.ZERO;

        list.add(CashflowForecastHistory.builder()
                .companyId(cid).periodId(periodId).month(month).year(year).forecastHeaderId(headerId)
                .rowKey("CLOSING_BALANCE").displayName("SỐ DƯ CUỐI KỲ").nature("closing_balance")
                .level(1).isBold(true).isGroup(true).sort(100)
                .forecastAmount(closingF).actualAmount(closingA).variance(closingA.subtract(closingF))
                .openForecastBalance(openTotal).openActualBalance(openTotal)
                .closeForecastBalance(closingF).closeActualBalance(closingA).isClosed(isClosed).status(1).build());
        list.add(buildSubBalanceSnapshotRow(cid, periodId, month, year, headerId, isClosed,
                "CLOSING_CASH", "5.1. Tiền mặt", "closing_balance", 101, openCash, openCash));
        list.add(buildSubBalanceSnapshotRow(cid, periodId, month, year, headerId, isClosed,
                "CLOSING_BANK", "5.2. Tiền gửi ngân hàng", "closing_balance", 102, openBank.add(netF), openBank.add(netA)));
        list.add(buildSubBalanceSnapshotRow(cid, periodId, month, year, headerId, isClosed,
                "CLOSING_DEPOSIT", "5.3. Kỳ phiếu / TGTK dưới 1 tháng", "closing_balance", 103, openDeposit, openDeposit));
    }

    private CashflowForecastHistory buildSubBalanceSnapshotRow(Long cid, Long periodId, Integer month, Integer year,
                                                               Long headerId, Integer isClosed,
                                                               String rowKey, String displayName, String nature,
                                                               int sort, BigDecimal fAmt, BigDecimal aAmt) {
        BigDecimal f = fAmt != null ? fAmt : BigDecimal.ZERO;
        BigDecimal a = aAmt != null ? aAmt : BigDecimal.ZERO;
        return CashflowForecastHistory.builder()
                .companyId(cid).periodId(periodId).month(month).year(year).forecastHeaderId(headerId)
                .rowKey(rowKey).displayName(displayName).nature(nature)
                .level(2).isBold(false).isGroup(false).sort(sort)
                .forecastAmount(f).actualAmount(a).variance(a.subtract(f))
                .isClosed(isClosed).status(1).build();
    }

    public BigDecimal resolveOpeningBalance(Long cid, String uid, Instant startDate, BigDecimal requestedOpeningBalance) {
        // Tầng 1: Người dùng chủ động nhập số dư đầu kỳ (khác 0)
        if (requestedOpeningBalance != null && requestedOpeningBalance.compareTo(BigDecimal.ZERO) != 0) {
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
        BigDecimal actualBalance = getCashflowBalanceResolver().resolveActualCashBalance(cid, uid, startDate);
        if (actualBalance != null && actualBalance.compareTo(BigDecimal.ZERO) != 0) {
            return actualBalance;
        }

        // Tầng 4: Mặc định bằng 0 nếu không có dữ liệu
        return BigDecimal.ZERO;
    }

    public CashBalanceBreakdownDTO resolveOpeningBalanceBreakdown(Long cid, String uid, Instant startDate, BigDecimal requestedOpeningBalance) {
        BigDecimal totalBalance = resolveOpeningBalance(cid, uid, startDate, requestedOpeningBalance);
        if (totalBalance == null || totalBalance.compareTo(BigDecimal.ZERO) == 0) {
            return new CashBalanceBreakdownDTO();
        }

        // Tầng 2: Nếu có snapshot kỳ trước đã lưu phân rã tiền mặt, tiền gửi, tiền gửi tiết kiệm
        if (requestedOpeningBalance == null) {
            Optional<CashflowForecastHeader> prevPeriodOpt = headerRepo
                    .findFirstByCompanyIdAndStatusAndStartDateLessThanOrderByStartDateDesc(cid, 1, startDate);
            if (prevPeriodOpt.isPresent()) {
                CashflowForecastHeader prevPeriod = prevPeriodOpt.get();
                CashflowForecastHistoryService histSvc = getHistoryService();
                if (histSvc != null) {
                    Optional<CashflowForecastHistory> prevCash = histSvc.getHistoryByPeriodAndRowKey(cid, prevPeriod.getId(), "CLOSING_CASH");
                    Optional<CashflowForecastHistory> prevBank = histSvc.getHistoryByPeriodAndRowKey(cid, prevPeriod.getId(), "CLOSING_BANK");
                    Optional<CashflowForecastHistory> prevDeposit = histSvc.getHistoryByPeriodAndRowKey(cid, prevPeriod.getId(), "CLOSING_DEPOSIT");

                    if (prevCash.isPresent() || prevBank.isPresent() || prevDeposit.isPresent()) {
                        BigDecimal c = prevCash.map(CashflowForecastHistory::getForecastAmount).orElse(BigDecimal.ZERO);
                        BigDecimal b = prevBank.map(CashflowForecastHistory::getForecastAmount).orElse(BigDecimal.ZERO);
                        BigDecimal d = prevDeposit.map(CashflowForecastHistory::getForecastAmount).orElse(BigDecimal.ZERO);
                        return CashBalanceBreakdownDTO.of(c, b, d);
                    }
                }
            }
        }

        // Tầng 3 hoặc Tầng 1: Lấy chi tiết phân rã từ GL
        CashBalanceBreakdownDTO actualBreakdown = getCashflowBalanceResolver().resolveActualCashBalanceBreakdown(cid, uid, startDate);
        BigDecimal c = actualBreakdown != null && actualBreakdown.getCashAmount() != null ? actualBreakdown.getCashAmount() : BigDecimal.ZERO;
        BigDecimal d = actualBreakdown != null && actualBreakdown.getDepositAmount() != null ? actualBreakdown.getDepositAmount() : BigDecimal.ZERO;
        BigDecimal b = totalBalance.subtract(c).subtract(d);
        if (b.compareTo(BigDecimal.ZERO) < 0 && actualBreakdown != null && actualBreakdown.getBankAmount() != null && actualBreakdown.getBankAmount().compareTo(BigDecimal.ZERO) > 0) {
            b = actualBreakdown.getBankAmount();
        }
        return CashBalanceBreakdownDTO.builder()
                .cashAmount(c)
                .bankAmount(b)
                .depositAmount(d)
                .totalAmount(totalBalance)
                .build();
    }

    private void saveSnapshotForPeriod(Long cid, String uid, CashflowForecastHeader header,
                                       CashBalanceBreakdownDTO openingBreakdown,
                                       List<CashflowForecastDetail> allDetails,
                                       BigDecimal totalInflow, BigDecimal totalOutflow,
                                       BigDecimal netCashflow, BigDecimal closingBalance) {
        CashflowForecastHistoryService histSvc = getHistoryService();
        if (histSvc == null || header == null) {
            return;
        }
        try {
            PeriodDTO period = erpMdModuleService != null && header.getStartDate() != null
                    ? erpMdModuleService.getPeriodByDate(cid, uid, header.getStartDate())
                    : null;
            Long periodId = period != null ? period.getId() : header.getId();
            YearMonth ym = CashflowCommonUtils.resolveYearMonthFromHeader(header);
            int month = ym != null ? ym.getMonthValue() : 1;
            int year = ym != null ? ym.getYear() : LocalDate.now().getYear();

            List<CashflowForecastHistory> snapshots = new ArrayList<>();

            Set<Long> parentTypeIds = collectParentTypeIds(allDetails);
            BigDecimal totalActualInflow = sumDetailByNature(allDetails, "inflow", parentTypeIds, CashflowForecastDetail::getActualAmount);
            BigDecimal totalActualOutflow = sumDetailByNature(allDetails, "outflow", parentTypeIds, CashflowForecastDetail::getActualAmount);

            BigDecimal netActual = totalActualInflow.subtract(totalActualOutflow);
            BigDecimal closingActual = openingBreakdown.getTotalAmount().add(netActual);

            // 1. SỐ DƯ TIỀN ĐẦU KỲ
            appendBalanceSnapshotRows(snapshots, cid, periodId, month, year, header.getId(), 0, openingBreakdown, closingBalance, closingActual);

            // 2. DÒNG TIỀN THU (Tổng)
            snapshots.add(CashflowForecastHistory.builder()
                    .companyId(cid)
                    .periodId(periodId)
                    .month(month)
                    .year(year)
                    .forecastHeaderId(header.getId())
                    .rowKey("INFLOW_TOTAL")
                    .displayName("DÒNG TIỀN THU")
                    .nature("inflow")
                    .level(1)
                    .isBold(true)
                    .isGroup(true)
                    .sort(20)
                    .forecastAmount(totalInflow)
                    .actualAmount(totalActualInflow)
                    .variance(totalActualInflow.subtract(totalInflow))
                    .isClosed(0)
                    .status(1)
                    .build());

            // Từng dòng detail chi tiết loại dòng tiền
            int sortIndex = 30;
            for (CashflowForecastDetail d : allDetails) {
                if (d.getStatus() != null && d.getStatus() == 0) continue;
                String rKey = StringUtils.hasText(d.getCashflowTypeCode())
                        ? "CF_" + d.getCashflowTypeCode().trim().toUpperCase()
                        : "DETAIL_" + d.getId();
                BigDecimal fAmt = d.getForecastAmount() != null ? d.getForecastAmount() : BigDecimal.ZERO;
                BigDecimal aAmt = d.getActualAmount() != null ? d.getActualAmount() : BigDecimal.ZERO;
                snapshots.add(CashflowForecastHistory.builder()
                        .companyId(cid)
                        .periodId(periodId)
                        .month(month)
                        .year(year)
                        .forecastHeaderId(header.getId())
                        .rowKey(rKey)
                        .displayName(d.getCashflowTypeName())
                        .cashflowTypeId(d.getCashflowTypeId())
                        .cashflowTypeCode(d.getCashflowTypeCode())
                        .nature(d.getNature() != null ? d.getNature().toLowerCase() : null)
                        .cashflowTypeGroup(d.getCashflowTypeGroup())
                        .cashflowTypeGroupName(d.getCashflowTypeGroupName())
                        .level(3)
                        .isBold(Integer.valueOf(1).equals(d.getIsBold()))
                        .isGroup(false)
                        .operation(d.getOperation())
                        .type(d.getType())
                        .sort(d.getSort() != null ? d.getSort() : sortIndex++)
                        .forecastAmount(fAmt)
                        .actualAmount(aAmt)
                        .variance(aAmt.subtract(fAmt))
                        .isClosed(0)
                        .status(1)
                        .build());
            }

            // 3. DÒNG TIỀN CHI (Tổng)
            snapshots.add(CashflowForecastHistory.builder()
                    .companyId(cid)
                    .periodId(periodId)
                    .month(month)
                    .year(year)
                    .forecastHeaderId(header.getId())
                    .rowKey("OUTFLOW_TOTAL")
                    .displayName("DÒNG TIỀN CHI")
                    .nature("outflow")
                    .level(1)
                    .isBold(true)
                    .isGroup(true)
                    .sort(80)
                    .forecastAmount(totalOutflow)
                    .actualAmount(totalActualOutflow)
                    .variance(totalActualOutflow.subtract(totalOutflow))
                    .isClosed(0)
                    .status(1)
                    .build());

            // 4. DÒNG TIỀN TRONG KỲ (Net Cashflow)
            snapshots.add(CashflowForecastHistory.builder()
                    .companyId(cid)
                    .periodId(periodId)
                    .month(month)
                    .year(year)
                    .forecastHeaderId(header.getId())
                    .rowKey("NET_CASHFLOW")
                    .displayName("DÒNG TIỀN TRONG KỲ")
                    .nature("net_cashflow")
                    .level(1)
                    .isBold(true)
                    .isGroup(false)
                    .sort(90)
                    .forecastAmount(netCashflow)
                    .actualAmount(netActual)
                    .variance(netActual.subtract(netCashflow))
                    .isClosed(0)
                    .status(1)
                    .build());

            // 5. SỐ DƯ CUỐI KỲ
            appendClosingSnapshotRows(snapshots, cid, periodId, month, year, header.getId(), 0, openingBreakdown, netCashflow, netActual, closingBalance, closingActual);

            histSvc.saveSnapshotsForHeader(cid, header.getId(), snapshots);
            log.info("Saved {} cashflow forecast history snapshot rows for cid={}, headerId={}", snapshots.size(), cid, header.getId());
        } catch (Exception ex) {
            log.error("Failed to save cashflow forecast snapshot for headerId={}: {}", header.getId(), ex.getMessage(), ex);
        }
    }

    private void syncOpeningBalanceToNextPeriod(Long cid, CashflowForecastHeader currentHeader) {
        List<CashflowForecastHeader> subsequentHeaders = headerRepo
                .findAllByCompanyIdAndStatusAndStartDateGreaterThanOrderByStartDateAsc(cid, 1, currentHeader.getStartDate());
        if (CollectionUtils.isEmpty(subsequentHeaders)) {
            Optional<CashflowForecastHeader> firstOpt = headerRepo
                    .findFirstByCompanyIdAndStatusAndStartDateGreaterThanOrderByStartDateAsc(cid, 1, currentHeader.getStartDate());
            if (firstOpt.isPresent()) {
                subsequentHeaders = Collections.singletonList(firstOpt.get());
            } else {
                return;
            }
        }
        CashflowForecastHeader prevHeader = currentHeader;
        for (CashflowForecastHeader nextHeader : subsequentHeaders) {
            BigDecimal prevClosing = prevHeader.getClosingBalance() != null ? prevHeader.getClosingBalance() : BigDecimal.ZERO;
            nextHeader.setOpeningBalance(prevClosing);
            BigDecimal nextNet = nextHeader.getNetCashflow() != null ? nextHeader.getNetCashflow() : BigDecimal.ZERO;
            nextHeader.setClosingBalance(prevClosing.add(nextNet));
            nextHeader.setModifiedDate(Instant.now());
            headerRepo.save(nextHeader);
            prevHeader = nextHeader;
        }
    }


    public List<CashflowForecastItemDTO> getDetails(Long headerId) {
        return getDetails(headerId, null, null, null);
    }

    public List<CashflowForecastItemDTO> getDetails(Long headerId, Instant fromDate, Instant toDate, String cashflowTypeCode) {
        if (headerId == null) {
            return Collections.emptyList();
        }
        List<CashflowForecastDetail> details = detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(headerId, 1);
        if (CollectionUtils.isEmpty(details)) {
            return Collections.emptyList();
        }
        Long cid = details.get(0).getCompanyId();
        cleanCancelledDocumentsFromDetails(cid, details);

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
        } else {
            Set<String> allowedSources = matchedCf != null ? CashflowCommonUtils.parseCsvSources(matchedCf.getForecastSources()) : Collections.emptySet();

            if (!allowedSources.isEmpty()) {
                // Có nguồn dự báo cấu hình: lấy các provider theo nguồn dự báo
                List<ForecastDocumentSourceProvider> candidates = targetMethod != null
                        ? new ArrayList<>(documentSourceRegistry.getProvidersForMethod(targetMethod))
                        : new ArrayList<>(documentSourceRegistry.getProviders(null, targetNature));
                for (String allowed : allowedSources) {
                    List<ForecastDocumentSourceProvider> extra = documentSourceRegistry.getProviders(allowed, targetNature);
                    if (!CollectionUtils.isEmpty(extra)) {
                        for (ForecastDocumentSourceProvider ep : extra) {
                            if (!candidates.contains(ep)) {
                                candidates.add(ep);
                            }
                        }
                    }
                }
                final Set<String> filterSet = allowedSources;
                activeProviders = candidates.stream()
                        .filter(p -> !"HISTORICAL".equalsIgnoreCase(p.getSource()))
                        .filter(p -> filterSet.contains(p.getSource().toUpperCase())
                                || (("LOAN".equalsIgnoreCase(p.getSource()) || "TREASURY".equalsIgnoreCase(p.getSource()))
                                    && filterSet.stream().anyMatch(s -> s.contains("LOAN") || s.contains("TREASURY")))
                                || ("LENDING".equalsIgnoreCase(p.getSource())
                                    && filterSet.stream().anyMatch(s -> s.contains("LENDING"))))
                        .collect(Collectors.toList());
            } else {
                // Không có source VÀ không có nguồn dự báo -> LẤY HẾT TẤT CẢ CÁC NGUỒN
                List<ForecastDocumentSourceProvider> allProviders = documentSourceRegistry.getProviders(null, targetNature);
                if (CollectionUtils.isEmpty(allProviders) && targetMethod != null) {
                    allProviders = documentSourceRegistry.getProvidersForMethod(targetMethod);
                }
                activeProviders = allProviders.stream()
                        .filter(p -> !"HISTORICAL".equalsIgnoreCase(p.getSource()))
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
            if (StringUtils.hasText(detail.getCashflowTypeCode())) {
                String code = detail.getCashflowTypeCode().trim().toUpperCase();
                itemsByCode.put(code, new ArrayList<>(parseItemsJson(detail.getSource())));
            }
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

        // 2. Cập nhật status (Sử dụng / Ngưng sử dụng) và số tiền (nếu có) cho các items
        if (!CollectionUtils.isEmpty(req.getItemStatusUpdates())) {
            for (BulkUpdateForecastItemsReq.ItemStatusUpdateDTO su : req.getItemStatusUpdates()) {
                if (su.getItemId() == null) continue;
                String code = StringUtils.hasText(su.getCashflowTypeCode()) ? su.getCashflowTypeCode().toUpperCase() : null;

                if (code != null && itemsByCode.containsKey(code)) {
                    for (CashflowForecastItemDTO item : itemsByCode.get(code)) {
                        if (su.getItemId().equals(item.getId())) {
                            if (su.getStatus() != null) {
                                item.setStatus(su.getStatus());
                            }
                            if (su.getAmount() != null) {
                                item.setAmount(su.getAmount());
                            }
                        }
                    }
                } else {
                    for (List<CashflowForecastItemDTO> itemList : itemsByCode.values()) {
                        for (CashflowForecastItemDTO item : itemList) {
                            if (su.getItemId().equals(item.getId())) {
                                if (su.getStatus() != null) {
                                    item.setStatus(su.getStatus());
                                }
                                if (su.getAmount() != null) {
                                    item.setAmount(su.getAmount());
                                }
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

        // 3.5. Cập nhật trực tiếp số tiền dự báo cho các chỉ tiêu từ giao diện (cho cả MANUAL và các chỉ tiêu được điều chỉnh số tiền)
        Map<String, BigDecimal> explicitForecastAmounts = new HashMap<>();
        Map<Long, BigDecimal> explicitForecastAmountsByDetailId = new HashMap<>();
        if (!CollectionUtils.isEmpty(req.getDetailAmountUpdates())) {
            for (BulkUpdateForecastItemsReq.DetailAmountUpdateDTO dau : req.getDetailAmountUpdates()) {
                if (dau.getForecastAmount() == null) continue;
                String code = StringUtils.hasText(dau.getCashflowTypeCode()) ? dau.getCashflowTypeCode().trim().toUpperCase() : null;
                CashflowForecastDetail targetDetail = null;
                if (dau.getDetailId() != null) {
                    targetDetail = details.stream().filter(d -> dau.getDetailId().equals(d.getId())).findFirst().orElse(null);
                }
                if (targetDetail == null && code != null) {
                    targetDetail = detailByCode.get(code);
                }
                if (targetDetail != null) {
                    targetDetail.setForecastAmount(dau.getForecastAmount());
                    if (targetDetail.getId() != null) {
                        explicitForecastAmountsByDetailId.put(targetDetail.getId(), dau.getForecastAmount());
                    }
                    String dCode = StringUtils.hasText(targetDetail.getCashflowTypeCode()) ? targetDetail.getCashflowTypeCode().trim().toUpperCase() : code;
                    if (dCode != null) {
                        explicitForecastAmounts.put(dCode, dau.getForecastAmount());
                        List<CashflowForecastItemDTO> currentItems = itemsByCode.computeIfAbsent(dCode, k -> new ArrayList<>());

                        // Tìm xem đã có item nhập/điều chỉnh thủ công (source = MANUAL) chưa
                        Optional<CashflowForecastItemDTO> manualOpt = currentItems.stream()
                                .filter(i -> "MANUAL".equalsIgnoreCase(i.getSource()))
                                .findFirst();

                        // Tính tổng các item không phải MANUAL
                        BigDecimal nonManualSum = currentItems.stream()
                                .filter(i -> !"MANUAL".equalsIgnoreCase(i.getSource()) && (i.getStatus() == null || i.getStatus() != 0))
                                .map(i -> {
                                    BigDecimal amt = i.getAmount();
                                    if (amt == null && i.getOriginalAmount() != null && i.getExchangeRate() != null) {
                                        amt = i.getOriginalAmount().multiply(i.getExchangeRate());
                                    }
                                    return amt != null ? amt : BigDecimal.ZERO;
                                })
                                .reduce(BigDecimal.ZERO, BigDecimal::add);

                        BigDecimal neededManualAmount = dau.getForecastAmount().subtract(nonManualSum);

                        if (manualOpt.isPresent()) {
                            manualOpt.get().setAmount(neededManualAmount);
                            manualOpt.get().setStatus(1);
                        } else if (CollectionUtils.isEmpty(currentItems)) {
                            CashflowForecastItemDTO mItem = CashflowForecastItemDTO.builder()
                                    .id(ID_GENERATOR.incrementAndGet())
                                    .companyId(cid)
                                    .forecastHeaderId(headerId)
                                    .cashflowTypeId(targetDetail.getCashflowTypeId())
                                    .cashflowTypeCode(targetDetail.getCashflowTypeCode())
                                    .cashflowTypeName(targetDetail.getCashflowTypeName())
                                    .forecastDate(header.getStartDate())
                                    .source("MANUAL")
                                    .forecastingMethod(targetDetail.getForecastingMethod() != null ? targetDetail.getForecastingMethod().name() : "MANUAL")
                                    .amount(dau.getForecastAmount())
                                    .description("Nhập số tiền dự báo thủ công")
                                    .status(1)
                                    .build();
                            currentItems.add(mItem);
                        } else if (neededManualAmount.compareTo(BigDecimal.ZERO) != 0) {
                            CashflowForecastItemDTO adjItem = CashflowForecastItemDTO.builder()
                                    .id(ID_GENERATOR.incrementAndGet())
                                    .companyId(cid)
                                    .forecastHeaderId(headerId)
                                    .cashflowTypeId(targetDetail.getCashflowTypeId())
                                    .cashflowTypeCode(targetDetail.getCashflowTypeCode())
                                    .cashflowTypeName(targetDetail.getCashflowTypeName())
                                    .forecastDate(header.getStartDate())
                                    .source("MANUAL")
                                    .forecastingMethod(targetDetail.getForecastingMethod() != null ? targetDetail.getForecastingMethod().name() : "MANUAL")
                                    .amount(neededManualAmount)
                                    .description("Điều chỉnh số tiền dự báo thủ công")
                                    .status(1)
                                    .build();
                            currentItems.add(adjItem);
                        }
                    }
                }
            }
        }

        // 4. Tính toán lại tổng tiền của từng detail (chỉ tính các item có status != 0) và lưu lại
        for (CashflowForecastDetail detail : details) {
            String code = StringUtils.hasText(detail.getCashflowTypeCode()) ? detail.getCashflowTypeCode().trim().toUpperCase() : null;
            if (code != null && itemsByCode.containsKey(code)) {
                List<CashflowForecastItemDTO> currentItems = itemsByCode.get(code);
                detail.setSource(writeItemsJson(currentItems));
            }
            detail.setUpdateBy(uid);
            detail.setModifiedDate(Instant.now());

            if (!StringUtils.hasText(detail.getOperation())) {
                if (detail.getId() != null && explicitForecastAmountsByDetailId.containsKey(detail.getId())) {
                    detail.setForecastAmount(explicitForecastAmountsByDetailId.get(detail.getId()));
                } else if (code != null && explicitForecastAmounts.containsKey(code)) {
                    detail.setForecastAmount(explicitForecastAmounts.get(code));
                } else if (code != null && itemsByCode.containsKey(code)) {
                    List<CashflowForecastItemDTO> currentItems = itemsByCode.get(code);
                    if (ForecastingMethod.MANUAL.equals(detail.getForecastingMethod()) && detail.getForecastAmount() != null && CollectionUtils.isEmpty(currentItems)) {
                        // Giữ nguyên số tiền manual đã nhập nếu danh sách item rỗng
                    } else {
                        detail.setForecastAmount(calculateDetailSum(currentItems));
                    }
                }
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
                .map(i -> {
                    BigDecimal amt = i.getAmount();
                    if (amt == null && i.getOriginalAmount() != null && i.getExchangeRate() != null) {
                        amt = i.getOriginalAmount().multiply(i.getExchangeRate());
                    }
                    return amt != null ? amt : BigDecimal.ZERO;
                })
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private Set<Long> collectParentTypeIds(List<CashflowForecastDetail> details) {
        if (CollectionUtils.isEmpty(details)) {
            return Collections.emptySet();
        }
        return details.stream()
                .filter(d -> d.getStatus() == null || d.getStatus() == 1)
                .map(CashflowForecastDetail::getCashflowTypeParentId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
    }

    private boolean isSummaryDetail(CashflowForecastDetail d, Set<Long> parentTypeIds) {
        return StringUtils.hasText(d.getOperation())
                || "SUMMARY".equalsIgnoreCase(d.getType())
                || (d.getCashflowTypeId() != null && parentTypeIds.contains(d.getCashflowTypeId()));
    }

    private BigDecimal sumDetailByNature(List<CashflowForecastDetail> details, String nature, Set<Long> parentTypeIds,
                                         java.util.function.Function<CashflowForecastDetail, BigDecimal> amountGetter) {
        return details.stream()
                .filter(d -> (d.getStatus() == null || d.getStatus() == 1)
                        && nature.equalsIgnoreCase(d.getNature())
                        && !isSummaryDetail(d, parentTypeIds))
                .map(amountGetter)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private ForecastingMethod resolveForecastingMethod(ForecastingMethod method, String nature, String code) {
        if (method != null && method != ForecastingMethod.AP_DIRECT_DUE_DATE && method != ForecastingMethod.AR_DIRECT_DUE_DATE) {
            return method;
        }
        if (StringUtils.hasText(code)) {
            String upper = code.toUpperCase();
            if (upper.contains("MANUAL")) {
                return ForecastingMethod.MANUAL;
            } else if (upper.contains("LENDING")) {
                return ForecastingMethod.LENDING_AMORTIZATION_SCHEDULE;
            } else if (upper.contains("TREASURY")) {
                if ("outflow".equalsIgnoreCase(nature)) {
                    return ForecastingMethod.LOAN_AMORTIZATION_SCHEDULE;
                } else {
                    return ForecastingMethod.LENDING_AMORTIZATION_SCHEDULE;
                }
            } else if (upper.contains("INFLOW")) {
                return ForecastingMethod.AR_DIRECT_DUE_DATE;
            } else if (upper.contains("OUTFLOW")) {
                return ForecastingMethod.AP_DIRECT_DUE_DATE;
            }
        }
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
        return null;
    }

    private List<CashflowForecastItemDTO> parseItemsJson(String sourceJson) {
        return com.xdp.erp.accounting.new_feature.utils.CashflowCommonUtils.parseItemsJson(objectMapper, sourceJson);
    }

    private String writeItemsJson(List<CashflowForecastItemDTO> items) {
        return com.xdp.erp.accounting.new_feature.utils.CashflowCommonUtils.writeItemsJson(objectMapper, items);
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
                .bankOpeningBalance(entity.getBankOpeningBalance())
                .cashOpeningBalance(entity.getCashOpeningBalance())
                .investmentOpeningBalance(entity.getInvestmentOpeningBalance())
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
                .cashflowTypeParentId(entity.getCashflowTypeParentId())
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
                .actualAmount(entity.getActualAmount())
                .source(entity.getSource())
                .sort(entity.getSort())
                .isBold(entity.getIsBold())
                .status(entity.getStatus())
                .build();
    }

    public List<CashflowForecastHeaderDTO> getExportDataV2(
            Long cid,
            Instant fromDate,
            Instant toDate) {

        if (cid == null || fromDate == null || toDate == null) {
            return Collections.emptyList();
        }

        List<CashflowForecastHeader> headers = headerRepo.findHeadersInDateRange(cid, fromDate, toDate);

        if (CollectionUtils.isEmpty(headers)) {
            return Collections.emptyList();
        }

        return headers.stream()
                .map(header -> {
                    CashflowForecastHeaderDTO dto = toHeaderDTO(header);

                    List<CashflowForecastDetail> details =
                            detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(
                                    header.getId(), 1);

                    List<CashflowForecastDetailDTO> detailDtos = details.stream()
                            .map(detail -> {
                                CashflowForecastDetailDTO detailDto = toDetailDTO(detail);
                                detailDto.setItems(parseItemsJson(detail.getSource()));
                                return detailDto;
                            })
                            .collect(Collectors.toList());

                    dto.setDetails(detailDtos);
                    return dto;
                })
                .collect(Collectors.toList());
    }
}
