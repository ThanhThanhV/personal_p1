package com.xdp.erp.accounting.new_feature.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.model.ApTransHeader;
import com.xdp.erp.accounting.model.ArTransHeader;
import com.xdp.erp.accounting.new_feature.constant.ApplicationConstant;
import com.xdp.erp.accounting.new_feature.dto.*;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastDetail;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastHeader;
import com.xdp.erp.accounting.new_feature.repo.CashflowForecastDetailRepo;
import com.xdp.erp.accounting.new_feature.repo.CashflowForecastHeaderRepo;
import com.xdp.erp.accounting.new_feature.strategy.ForecastDataProviderStrategy;
import com.xdp.erp.accounting.new_feature.strategy.ForecastStrategyRegistry;
import com.xdp.erp.accounting.repo.ApTransHeaderRepo;
import com.xdp.erp.accounting.repo.ArTransHeaderRepo;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.erp.CashflowTypeDTO;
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
    private final ApTransHeaderRepo apTransHeaderRepo;
    private final ArTransHeaderRepo arTransHeaderRepo;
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
                .orElseThrow(() -> new BusinessException(ApplicationConstant.CASHFLOW_FORECAST_NOT_FOUND));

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
                .orElseThrow(() -> new BusinessException(ApplicationConstant.CASHFLOW_FORECAST_NOT_FOUND));
        return getById(cid, header.getId());
    }

    @Transactional
    public CashflowForecastHeaderDTO create(Long cid, String uid, CreateCashflowForecastReq req) {
        if (headerRepo.existsByCompanyIdAndForecastPeriodAndStatus(cid, req.getForecastPeriod(), 1)) {
            throw new BusinessException(ApplicationConstant.CASHFLOW_FORECAST_PERIOD_ALREADY_EXISTS);
        }

        BigDecimal openingBal = req.getOpeningBalance();
        if (openingBal == null) {
            Optional<CashflowForecastHeader> prevPeriod = headerRepo
                    .findFirstByCompanyIdAndStatusAndStartDateLessThanOrderByStartDateDesc(cid, 1, req.getStartDate());
            if (prevPeriod.isPresent() && prevPeriod.get().getClosingBalance() != null) {
                openingBal = prevPeriod.get().getClosingBalance();
            } else {
                openingBal = BigDecimal.ZERO;
            }
        }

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
                .orElseThrow(() -> new BusinessException(ApplicationConstant.CASHFLOW_FORECAST_NOT_FOUND));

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
                .orElseThrow(() -> new BusinessException(ApplicationConstant.CASHFLOW_FORECAST_NOT_FOUND));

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
    }

    @Transactional
    public CashflowForecastHeaderDTO generateForecast(Long cid, String uid, Long headerId) {
        CashflowForecastHeader header = headerRepo.findByIdAndCompanyIdAndStatus(headerId, cid, 1)
                .orElseThrow(() -> new BusinessException(ApplicationConstant.CASHFLOW_FORECAST_NOT_FOUND));

        // 1. Lấy toàn bộ danh mục Loại dòng tiền (CashflowType) từ md-service
        List<CashflowTypeDTO> allCashflowTypes = erpMdModuleService.getAllCashflowTypes(cid, uid);
        if (CollectionUtils.isEmpty(allCashflowTypes)) {
            throw new BusinessException(ApplicationConstant.CASHFLOW_FORECAST_DETAIL_TYPE_NOT_FOUND);
        }

        // Sắp xếp theo sort tăng dần
        allCashflowTypes.sort(Comparator.comparing(c -> c.getSort() != null ? c.getSort() : 999));

        // 2. Lấy toàn bộ danh mục Loại giao dịch (TransactionType) từ md-service
        List<TransactionTypeDTO> allTransactionTypes = erpMdModuleService.getTransactionTypeDTOs(cid, uid);
        Map<Long, List<TransactionTypeDTO>> transTypesByCashflowId = new HashMap<>();
        if (!CollectionUtils.isEmpty(allTransactionTypes)) {
            transTypesByCashflowId = allTransactionTypes.stream()
                    .filter(t -> t.getCashflowTypeId() != null)
                    .collect(Collectors.groupingBy(TransactionTypeDTO::getCashflowTypeId));
        }

        // 3. Quét toàn bộ hóa đơn AP và AR hợp lệ trong kỳ
        List<ApTransHeader> apInvoices = apTransHeaderRepo.findApprovedInvoicesForForecast(
                cid, header.getStartDate(), header.getEndDate()
        );
        List<ArTransHeader> arInvoices = arTransHeaderRepo.findApprovedInvoicesForForecast(
                cid, header.getStartDate(), header.getEndDate()
        );

        // 4. Dọn dẹp chi tiết cũ
        detailRepo.deleteByForecastHeaderId(headerId);

        List<CashflowForecastDetail> allDetails = new ArrayList<>();

        // 5. Bước 1: Thu thập số liệu cho từng Loại dòng tiền
        for (CashflowTypeDTO cfType : allCashflowTypes) {
            List<CashflowForecastItemDTO> itemDtos = new ArrayList<>();
            BigDecimal sumAmount = BigDecimal.ZERO;

            ForecastingMethod method = resolveForecastingMethod(cfType);

            if (method != null) {
                Optional<ForecastDataProviderStrategy> strategyOpt = strategyRegistry.getStrategy(method);
                if (strategyOpt.isPresent()) {
                    List<TransactionTypeDTO> mappedTrans = transTypesByCashflowId.getOrDefault(cfType.getId(), Collections.emptyList());
                    itemDtos = strategyOpt.get().collectForecastItems(
                            cid, uid, header.getStartDate(), header.getEndDate(),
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
                    .source(writeItemsJson(itemDtos))
                    .status(1)
                    .createBy(uid)
                    .updateBy(uid)
                    .createDate(Instant.now())
                    .modifiedDate(Instant.now())
                    .build();

            allDetails.add(detail);
        }

        // 6. Bước 2: Tính toán các Loại dòng tiền có công thức toán học (operation / SpEL)
        Map<String, BigDecimal> cashflowValues = new HashMap<>();
        for (CashflowForecastDetail d : allDetails) {
            if (StringUtils.hasText(d.getCashflowTypeCode())) {
                cashflowValues.put(d.getCashflowTypeCode(), d.getForecastAmount() != null ? d.getForecastAmount() : BigDecimal.ZERO);
            }
        }

        for (CashflowForecastDetail d : allDetails) {
            if (StringUtils.hasText(d.getOperation())) {
                BigDecimal computed = operationEvaluator.evaluate(d.getOperation(), cashflowValues);
                d.setForecastAmount(computed);
                if (StringUtils.hasText(d.getCashflowTypeCode())) {
                    cashflowValues.put(d.getCashflowTypeCode(), computed);
                }
            }
        }

        detailRepo.saveAll(allDetails);

        // 7. Bước 3: Tính toán Dòng tiền thuần và Tiền cuối kỳ
        BigDecimal totalInflow = allDetails.stream()
                .filter(d -> "inflow".equalsIgnoreCase(d.getNature()) && !StringUtils.hasText(d.getOperation()))
                .map(d -> d.getForecastAmount() != null ? d.getForecastAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalOutflow = allDetails.stream()
                .filter(d -> "outflow".equalsIgnoreCase(d.getNature()) && !StringUtils.hasText(d.getOperation()))
                .map(d -> d.getForecastAmount() != null ? d.getForecastAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Tự động quét tiền tồn đầu kỳ từ tiền tồn cuối kỳ của kỳ trước (nếu có kỳ trước)
        Optional<CashflowForecastHeader> prevPeriod = headerRepo
                .findFirstByCompanyIdAndStatusAndStartDateLessThanOrderByStartDateDesc(cid, 1, header.getStartDate());
        if (prevPeriod.isPresent() && prevPeriod.get().getClosingBalance() != null) {
            header.setOpeningBalance(prevPeriod.get().getClosingBalance());
        } else if (header.getOpeningBalance() == null) {
            header.setOpeningBalance(BigDecimal.ZERO);
        }

        BigDecimal opening = header.getOpeningBalance();
        BigDecimal net = totalInflow.subtract(totalOutflow);
        BigDecimal closing = opening.add(net);

        header.setNetCashflow(net);
        header.setClosingBalance(closing);
        header.setUpdateBy(uid);
        header.setModifiedDate(Instant.now());
        headerRepo.save(header);

        return getById(cid, headerId);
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
                .orElseThrow(() -> new BusinessException(ApplicationConstant.CASHFLOW_FORECAST_NOT_FOUND));

        List<CashflowForecastDetail> details = detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(headerId, 1);
        CashflowForecastDetail targetDetail = details.stream()
                .filter(d -> (req.getCashflowTypeId() != null && req.getCashflowTypeId().equals(d.getCashflowTypeId()))
                        || (StringUtils.hasText(req.getCashflowTypeCode()) && req.getCashflowTypeCode().equalsIgnoreCase(d.getCashflowTypeCode())))
                .findFirst()
                .orElseThrow(() -> new BusinessException(ApplicationConstant.CASHFLOW_FORECAST_DETAIL_TYPE_NOT_FOUND));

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
                .orElseThrow(() -> new BusinessException(ApplicationConstant.CASHFLOW_FORECAST_NOT_FOUND));

        List<CashflowForecastDetail> details = detailRepo.findByForecastHeaderIdAndStatusOrderBySortAsc(headerId, 1);
        CashflowForecastDetail targetDetail = details.stream()
                .filter(d -> d.getCashflowTypeCode().equalsIgnoreCase(cashflowTypeCode))
                .findFirst()
                .orElseThrow(() -> new BusinessException(ApplicationConstant.CASHFLOW_FORECAST_DETAIL_TYPE_NOT_FOUND));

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
