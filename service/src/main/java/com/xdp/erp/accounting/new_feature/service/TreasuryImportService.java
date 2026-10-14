package com.xdp.erp.accounting.new_feature.service;

import com.xdp.erp.accounting.dto.ApTransDetailDTO;
import com.xdp.erp.accounting.dto.ApTransHeaderDTO;
import com.xdp.erp.accounting.dto.InvoiceDTO;
import com.xdp.erp.accounting.dto.ManagementAccountingDTO;
import com.xdp.erp.accounting.model.ApTransDetails;
import com.xdp.erp.accounting.model.ApTransHeader;
import com.xdp.erp.accounting.model.CoElement;
import com.xdp.erp.accounting.model.CoElementDetail;
import com.xdp.erp.accounting.new_feature.dto.TreasuryPaymentDTO;
import com.xdp.erp.accounting.new_feature.dto.request.CreateApTransHeaderPayment;
import com.xdp.erp.accounting.new_feature.model.TreasuryPayment;
import com.xdp.erp.accounting.new_feature.repo.TreasuryPaymentRepo;
import com.xdp.erp.accounting.repo.custom.RunningImportRepo;
import com.xdp.erp.accounting.request.CreateApTransHeader;
import com.xdp.erp.accounting.request.importExel.ApTransImport;
import com.xdp.erp.accounting.request.importExel.ImportModelResponse;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.service.InvoiceService;
import com.xdp.erp.accounting.service.SupportService;
import com.xdp.erp.accounting.share.dto.CoElementDTO;
import com.xdp.erp.accounting.share.dto.CoElementDetailDTO;
import com.xdp.erp.accounting.share.dto.GlTransDetailsSegmentDTO;
import com.xdp.erp.accounting.utils.CommonDataUtils;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.erp.accounting.utils.ConstantsAccounting;
import com.xdp.fm.sdk.utils.AppConstants;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MessageContext;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.md.sdk.dto.erp.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class TreasuryImportService {

    private final RunningImportRepo runningImportRepo;
    private final TreasuryPaymentRepo treasuryPaymentRepo;
    private final ErpMdModuleService erpMdModuleService;
    private final InvoiceService invoiceService;
    private final SupportService supportService;

    public List<CreateApTransHeaderPayment> importPaymentAp(
            Long cid,
            String uid,
            List<CreateApTransHeaderPayment> requests) {

        if (requests == null || requests.isEmpty()) {
            return requests;
        }

        // Map dòng import theo no
        Map<String, CreateApTransHeaderPayment> requestMap = requests.stream()
                .collect(Collectors.toMap(
                        CreateApTransHeaderPayment::getNo,
                        Function.identity()
                ));

        // Import toàn bộ AP một lần
        List<CreateApTransHeader> apRequests = requests.stream()
                .map(CreateApTransHeaderPayment::getCreateApTransHeader)
                .toList();

        // validate + import AP
        List<CreateApTransHeader> apResults = importAp(cid, uid, apRequests);

        // Ghép AP với Payment theo no
        List<TreasuryPayment> savedPayments = new ArrayList<>();
        for (CreateApTransHeader ap : apResults) {
            CreateApTransHeaderPayment request = requestMap.get(ap.getNo());

            if (request == null) {
                continue;
            }

            TreasuryPaymentDTO paymentDTO = request.getTreasuryPayment();
            paymentDTO.setReferenceTransactionId(ap.getId());
            paymentDTO.setReferenceTransaction("AP");

            savedPayments.add(TreasuryPayment.of(cid, uid, paymentDTO));

        }

        treasuryPaymentRepo.saveAll(savedPayments);

        return requests;
    }

    public ImportModelResponse<CreateApTransHeaderPayment> validateImportPaymentAP(
            Long cid,
            String uid,
            List<CreateApTransHeaderPayment> requests) {

        if (CollectionUtils.isEmpty(requests)) {
            throw new BusinessException(AppConstants.ValidationCode.data_not_found);
        }

        // 1. Map request tổng hợp theo no
        Map<String, CreateApTransHeaderPayment> requestMap = new HashMap<>();

        for (CreateApTransHeaderPayment request : requests) {
            if (request.getNo() == null || requestMap.putIfAbsent(
                    request.getNo(), request) != null) {
                throw new IllegalArgumentException("Số thứ tự dòng import bị thiếu hoặc trùng: " + request.getNo());
            }
        }

        // 2. Tách danh sách AP
        List<CreateApTransHeader> apRequests = requests.stream()
                .map(CreateApTransHeaderPayment::getCreateApTransHeader)
                .toList();

        // 3. Tái sử dụng validation AP hiện tại
        ImportModelResponse<CreateApTransHeader> apResponse = validateImportAP(cid, uid, apRequests);

        Set<String> invalidApNos = apResponse.getListInvalid().stream()
                .map(CreateApTransHeader::getNo)
                .collect(Collectors.toSet());

        // 4. Tổng hợp kết quả validation cho request Payment + AP
        List<CreateApTransHeaderPayment> listValid = new ArrayList<>();
        List<CreateApTransHeaderPayment> listInvalid = new ArrayList<>();

        for (CreateApTransHeaderPayment request : requests) {
            CreateApTransHeader ap = request.getCreateApTransHeader();

            List<String> fieldErrors = new ArrayList<>();
            List<String> errorMessages = new ArrayList<>();

            // Lấy lỗi validation AP
            if (ap.getFieldErrors() != null) {
                fieldErrors.addAll(ap.getFieldErrors());
            }

            if (ap.getErrorMessage() != null) {
                errorMessages.addAll(ap.getErrorMessage());
            }

            // 5. Validate riêng Payment
            TreasuryPaymentDTO payment = request.getTreasuryPayment();

            if (payment == null) {
                fieldErrors.add("treasuryPayment");
                errorMessages.add("Thông tin Payment không được để trống");
            } else {
                // Bổ sung các quy tắc validate Payment tại đây.
                // Ví dụ: kiểm tra ngày, số tiền, phương thức thanh toán...
            }

            request.setFieldErrors(fieldErrors);
            request.setErrorMessage(errorMessages);

            // Chỉ hợp lệ khi cả AP và Payment đều hợp lệ
            if (!invalidApNos.contains(request.getNo()) && fieldErrors.isEmpty()) {
                listValid.add(request);
            } else {
                listInvalid.add(request);
            }
        }

        ImportModelResponse<CreateApTransHeaderPayment> response = new ImportModelResponse<>();

        response.setListValid(listValid);
        response.setListInvalid(listInvalid);
        response.setListDuplicate(new ArrayList<>());
        response.setCountDuplicate(apResponse.getCountDuplicate());

        return response;
    }

    public ImportModelResponse<CreateApTransHeader> validateImportAP(Long cid, String uid, List<CreateApTransHeader> requests) {
        if (CollectionUtils.isEmpty(requests)) throw new BusinessException(AppConstants.ValidationCode.data_not_found);
        int line = 1;
        int duplicate = 0;
        List<CreateApTransHeader> listValid = new ArrayList<>();
        List<CreateApTransHeader> listInValid = new ArrayList<>();
        List<CreateApTransHeader> listDuplicate = new ArrayList<>();
        //getBaseCurrency
        ExchangeRateDTO baseExchangeRate = erpMdModuleService.getBaseExchangeRate(cid, uid);
        Set<Long> ListIds = new HashSet<>();
        requests.forEach(request ->{
            if (request.getItems() != null && !request.getItems().isEmpty()) {
                for (var item : request.getItems()) {
                    if (item.getAccountId() != null) {
                        ListIds.add(item.getAccountId());
                    }
                }
            }
        });
        List<ManagementAccountingDTO> managementAccountingDTOS = erpMdModuleService.getAccountManagementDTOs(cid, uid);
        List<Long> accountIdList = managementAccountingDTOS.stream()
                .map(ManagementAccountingDTO::getAccountId)
                .filter(Objects::nonNull)
                .toList();
        List<ErpAccountDTO> ErpAccountDTOList = erpMdModuleService.listAccountByIds(cid, uid, ListIds);
        for (CreateApTransHeader request : requests) {
            boolean valid = true;
            List<String> fieldErrs = new ArrayList<>();
            List<String> errMessages = new ArrayList<>();
            if (Objects.isNull(request.getTransactionTypeId())) {
                valid = false;
                fieldErrs.add("transactionTypeId");
                errMessages.add(MessageContext.getMessage("transaction_type_id_is_null", new Object[]{line}));
            }
            if (Objects.isNull(request.getFromCurrencyId())) {
                valid = false;
                fieldErrs.add("currencyId");
                errMessages.add(MessageContext.getMessage("currency_id_is_null", new Object[]{line}));
            }
            if (Objects.isNull(request.getPostingDate())) {
                valid = false;
                fieldErrs.add("postingDate");
                errMessages.add(MessageContext.getMessage("posting_date_is_null", new Object[]{line}));
            }
            if (Objects.isNull(request.getDocDate())) {
                valid = false;
                fieldErrs.add("docDate");
                errMessages.add(MessageContext.getMessage("doc_date_is_null", new Object[]{line}));
            }
            if (Objects.isNull(request.getVendorId())) {
                valid = false;
                fieldErrs.add("vendorId");
                errMessages.add(MessageContext.getMessage("vendor_id_is_null", new Object[]{line}));
            }
            if (Objects.isNull(request.getSobId())) {
                valid = false;
                fieldErrs.add("sobId");
                errMessages.add(MessageContext.getMessage("sob_id_is_null", new Object[]{line}));
            }
            if (Objects.isNull(request.getDescription())) {
                valid = false;
                fieldErrs.add("description");
                errMessages.add(MessageContext.getMessage("description_is_null", new Object[]{line}));
            }
            if (Objects.isNull(request.getPeriodId())) {
                valid = false;
                fieldErrs.add("periodId");
                errMessages.add(MessageContext.getMessage("period_id_is_null", new Object[]{line}));
            }
            if (request.getExchangeRate() == null) {
                valid = false;
                fieldErrs.add("exchangeRate");
                errMessages.add(MessageContext.getMessage("exchange_rate_is_null", new Object[]{line}));
            }
            //moduleId
            if (Objects.isNull(request.getModuleId())) {
                valid = false;
                fieldErrs.add("moduleId");
                errMessages.add(MessageContext.getMessage("module_id_is_null", new Object[]{line}));
            }
            //postingType
            if (Objects.isNull(request.getPostingType())) {
                valid = false;
                fieldErrs.add("postingType");
                errMessages.add(MessageContext.getMessage("posting_type_is_null", new Object[]{line}));
            }
            //Description
            if (Objects.isNull(request.getDescription())) {
                valid = false;
                fieldErrs.add("description");
                errMessages.add(MessageContext.getMessage("description_must_be_null", new Object[]{line}));
            }
            Set<Long> listAccountIds = new HashSet<Long>();
            for (var item : request.getItems()) {
                if (Objects.isNull(item.getDescription())) {
                    valid = false;
                    fieldErrs.add("description");
                    errMessages.add(MessageContext.getMessage("description_must_be_null", new Object[]{line}));
                }

                if (item.getAccountId() != null) {
                    listAccountIds.add(item.getAccountId());
                } else {
                    valid = false;
                    fieldErrs.add("items");
                    errMessages.add(MessageContext.getMessage("account_id_is_null", new Object[]{line}));
                    break;
                }
            }
            List<ErpAccountDTO> accountIds = ErpAccountDTOList.stream()
                    .filter(account -> listAccountIds.contains(account.getId()))
                    .toList();

            for (var accountId : accountIds) {
                if (accountId.getCurrencyId().equals(baseExchangeRate.getFromCurrency())) {
                    continue;
                } else {
                    if (accountId.getCurrencyId().equals(request.getFromCurrencyId())) {
                        continue;
                    } else {
                        valid = false;
                        fieldErrs.add("items");
                        errMessages.add(MessageContext.getMessage("currency-account-not-equals-currency-transaction", new Object[]{line}));
                        break;
                    }
                }
            }
            BigDecimal debit = BigDecimal.ZERO;
            BigDecimal credit = BigDecimal.ZERO;
            for (ApTransDetailDTO glItem : request.getItems()) {
                //validate credit - debit = 0
                if (glItem.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                    if (glItem.getLocalAmount() != null) {
                        debit = debit.add(glItem.getLocalAmount());
                    }
                } else {
                    if (glItem.getLocalAmount() != null) {
                        credit = credit.add(glItem.getLocalAmount());
                    }
                }
                Long accountId = glItem.getAccountId();
                if (accountIdList.contains(accountId)) {
                    if (Objects.isNull(glItem.getSegments()) || glItem.getSegments().isEmpty()) {
                        valid = false;
                        fieldErrs.add("items");
                        errMessages.add(MessageContext.getMessage("segment_is_null", new Object[]{line}));
                    }
                }
            }
            if (debit.abs().subtract(credit.abs()).compareTo(BigDecimal.ZERO) != 0) {
                valid = false;
                fieldErrs.add("items");
                errMessages.add(MessageContext.getMessage("debit_and_credit_not_equal", new Object[]{line}));
            }
            request.setFieldErrors(fieldErrs);
            request.setErrorMessage(errMessages);
            line++;
            if (valid) {
                listValid.add(request);
            } else {
                listInValid.add(request);
            }
        }
        ImportModelResponse<CreateApTransHeader> response = new ImportModelResponse<>();
        response.setListInvalid(listInValid);
        response.setListValid(listValid);
        response.setListDuplicate(listDuplicate);
        response.setCountDuplicate(duplicate);
        return response;
    }

    public List<CreateApTransHeader> importAp(Long cid, String uid, List<CreateApTransHeader> requests) {
        ImportModelResponse<CreateApTransHeader> result = validateImportAP(cid, uid, requests);
        if (result.getListInvalid() != null && !result.getListInvalid().isEmpty()) {
            throw new BusinessException(Constants.ValidationCode.data_invalid);
        }
        List<ApTransHeaderDTO> results = new ArrayList<>();
        List<ApTransHeader> savedHeaders = new ArrayList<>();
        List<ApTransDetails> savedDetails = new ArrayList<>();
        List<CoElement> savedCoElements = new ArrayList<>();
        List<CoElementDetail> savedCoElementDetails = new ArrayList<>();
        Long salePersonId = null;
        //create transaction header
        if (!uid.equals("system")) {
            ExtendSalePersonDTO salePersonDTO = erpMdModuleService.getSalePersonByUid(cid, uid);
            salePersonId = salePersonDTO.getId();
        } else {
            salePersonId = 1L;
        }
        // Batch fetch period 1 lần cho cả import thay vì gọi getPeriod() per-row (tránh N+1 REST call).
        List<Long> periodIds = requests.stream()
                .map(CreateApTransHeader::getPeriodId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        Map<Long, Long> periodFiscalYearMap = periodIds.isEmpty() ? Collections.emptyMap()
                : erpMdModuleService.listPeriodByIds(cid, uid, periodIds).stream()
                .filter(p -> p.getId() != null && p.getFiscalYearId() != null)
                .collect(Collectors.toMap(PeriodDTO::getId, PeriodDTO::getFiscalYearId, (a, b) -> a));
        for (CreateApTransHeader request : requests) {
            request.setSalePersonId(salePersonId);
            ApTransImport apByImport = createApByImport(cid, uid, request, false, periodFiscalYearMap);
            ApTransHeader apTransHeader = apByImport.getApTransHeader();
            if (apTransHeader != null) {
                savedHeaders.add(apTransHeader);
            }
            List<ApTransDetails> glTransDetails = apByImport.getApTransDetails();
            if (glTransDetails != null && !glTransDetails.isEmpty()) {
                savedDetails.addAll(glTransDetails);
            }
            List<CoElement> coElements = apByImport.getSavedCoElements();
            if (coElements != null && !coElements.isEmpty()) {
                savedCoElements.addAll(coElements);
            }
            List<CoElementDetail> coElementDetails = apByImport.getSavedCoElementDetails();
            if (coElementDetails != null && !coElementDetails.isEmpty()) {
                savedCoElementDetails.addAll(coElementDetails);
            }
        }
        List<ApTransHeader> apTransHeaders = runningImportRepo.insertApTransHeader(cid, uid, savedHeaders);
        List<ApTransDetails> apTransDetails = runningImportRepo.insertApTransDetails(cid, uid, savedDetails);
        List<CoElement> coElements = runningImportRepo.insertOrUpdateCoElement(cid, uid, savedCoElements);
        List<CoElementDetail> coElementDetails = runningImportRepo.insertOrUpdateCoElementDetail(cid, uid, savedCoElementDetails);
        return requests;
    }

    public ApTransImport createApByImport(Long cid, String uid, CreateApTransHeader request, boolean postFm, Map<Long, Long> periodFiscalYearMap) {
        ApTransImport mapResult = new ApTransImport();
        List<ApTransDetails> listDetails = new ArrayList<>();
        ApTransHeader apTransHeader = ApTransHeader.of(cid, uid, request);
        apTransHeader.setId(null);
        apTransHeader.setCompanyId(cid);
        apTransHeader.setCreateBy(uid);
        apTransHeader.setUpdateBy(uid);
        apTransHeader.setStatus(Constants.ENTITY_ACTIVE);
        apTransHeader.setType("AP");
        syncFiscalYearId(apTransHeader, periodFiscalYearMap);
        apTransHeader.setId(SnowflakeId.getInstance().nextId());
        request.setId(apTransHeader.getId());
        request.setDocumentNumber(apTransHeader.getDocumentNumber());
        if(request.getBaseLineDate() != null) {
            apTransHeader.setBaseLineDate(request.getBaseLineDate());
        }
        if(request.getTermId() != null){
            apTransHeader.setTermId(request.getTermId());
            // Lay du lieu Dieu khoan thanh toan Map theo ID
            Map<Long, TermDTO> termDTOByMap = CommonDataUtils.getTermDTOByMap(cid, uid, org.apache.commons.lang3.StringUtils.EMPTY);
            TermDTO termDTO = termDTOByMap.getOrDefault(request.getTermId(), new TermDTO());
            if (request.getBaseLineDate() != null) {
                apTransHeader.setBaseLineDate(
                        request.getBaseLineDate()
                );
                Instant baseDate = request.getBaseLineDate();

                Instant newDate = baseDate.plus(
                        Math.toIntExact(termDTO.getTerm()),
                        ChronoUnit.DAYS
                );
                // set due date
                apTransHeader.setDueDate(newDate);
            }
        }
        if(request.getInternalUnit() != null){
            apTransHeader.setInternalTransaction(true);
            apTransHeader.setInternalUnit(request.getInternalUnit());
        }
        //create invoiceFormatLog
        if (request.getDocumentNumber() == null || request.getDocumentNumber().isEmpty()) {
            String documentNumber = generateCode(cid, uid, apTransHeader.getPostingDate());
            apTransHeader.setDocumentNumber(documentNumber);
        }
        //coElement
        List<Integer> accountType = new ArrayList<>();
        accountType.add(Constants.ACCOUNT_TYPE_REVENUE_COST);
        accountType.add(Constants.ACCOUNT_TYPE_BALANCE_SHEET);
        accountType.add(Constants.ACCOUNT_TYPE_EXPENSE_ITEM);
        String accountTypeStr = accountType.stream()
                .map(Object::toString)
                .collect(Collectors.joining(","));

        List<ErpAccountDTO> listAccountByType = erpMdModuleService.listAccountIds(cid, uid, accountTypeStr); //type of account

        List<Long> accountsRevenueCost = new ArrayList<>();
        List<Long> accountsBalanceSheet = new ArrayList<>();
        List<Long> accountsExpense = new ArrayList<>();

        for (ErpAccountDTO erpAccountDTO : listAccountByType) {
            if (erpAccountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_REVENUE_COST)) {
                accountsRevenueCost.add(erpAccountDTO.getId());
            }
            if (erpAccountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_BALANCE_SHEET)) {
                accountsBalanceSheet.add(erpAccountDTO.getId());
            }
            if (erpAccountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_EXPENSE_ITEM)) {
                accountsExpense.add(erpAccountDTO.getId());
            }
        }
        //insert invoice
        var resultInvoice = new InvoiceDTO();
        if(request.getInvoiceDate() != null){
            var invoiceDTO = new InvoiceDTO();
            invoiceDTO.setTransHeaderId(apTransHeader.getId());
            invoiceDTO.setInvoiceFormat(request.getInvoiceFormat());
            invoiceDTO.setInvoiceNumber(request.getInvoiceNo());
            invoiceDTO.setPartnerIssueId(request.getPartnerIssueId());
            invoiceDTO.setInvoiceSign(request.getInvoiceSign());
            invoiceDTO.setUrl(request.getUrl());
            invoiceDTO.setInvoiceDate(request.getInvoiceDate());
            invoiceDTO.setTaxType(Constants.TAX_TYPE.input.v());
            invoiceDTO.setPostingDate(request.getPostingDate());
            invoiceDTO.setSrcApp(Constants.MODULE_ID.AP.v());
            invoiceDTO.setTaxCategory(request.getTaxCategory());
            resultInvoice = invoiceService.create(cid, uid, invoiceDTO);
        }
        List<CoElement> savedCoElements = new ArrayList<>();
        List<CoElementDetail> savedCoElementDetails = new ArrayList<>();
        //end invoice
        for (ApTransDetailDTO item : request.getItems()) {
            CoElement coElement;
            List<CoElementDetail> savedCoElementDetailList = new ArrayList<>();
            item.setApTransHeaderId(apTransHeader.getId());
            ApTransDetails arTransDetails = createTransDetailImport(cid, uid, request.getPostingType(), item, apTransHeader);
            item.setId(arTransDetails.getId());
            listDetails.add(arTransDetails);
            if (hasSegment(item)) {
                //create coElement
                item.setId(arTransDetails.getId());
                coElement = createCoElementImport(cid, uid, item, accountsRevenueCost, accountsExpense, savedCoElementDetailList);
                savedCoElements.add(coElement);
                savedCoElementDetails.addAll(savedCoElementDetailList);
            }
        }
        mapResult.setApTransHeader(apTransHeader);
        mapResult.setApTransDetails(listDetails);
        mapResult.setSavedCoElements(savedCoElements);
        mapResult.setSavedCoElementDetails(savedCoElementDetails);
        return mapResult;
    }

    private CoElement createCoElementImport(Long cid, String uid, ApTransDetailDTO item, List<Long> accountsRevenueCost, List<Long> accountsExpense
            , List<CoElementDetail> savedCoElementDetails) {
        CoElementDTO coElementDTO = CoElement.toDTOFromApDetailsDTO(cid, uid, item);
        CoElement coElement = CoElement.of(cid, uid, coElementDTO);

        coElement.setCompanyId(cid);
        coElement.setCreateBy(uid);
        coElement.setUpdateBy(uid);
        coElement.setStatus(Constants.ENTITY_ACTIVE);
        coElement.setId(SnowflakeId.getInstance().nextId());
        if (accountsRevenueCost.contains(item.getAccountId()) || accountsExpense.contains(item.getAccountId())) {
            coElement.setTransactionItemId(item.getId());
            List<GlTransDetailsSegmentDTO> segments = item.getSegments();
            if (segments != null && !segments.isEmpty()) {
                for (GlTransDetailsSegmentDTO segment : segments) {
                    CoElementDetail coElementDetail;
                    coElementDetail = createCoElementDetailImport(cid, uid, segment, coElement);
                    savedCoElementDetails.add(coElementDetail);
                }
            }
        }
        return coElement;
    }

    public CoElementDetail createCoElementDetailImport(Long cid, String uid, GlTransDetailsSegmentDTO segment, CoElement coElement) {
        CoElementDetailDTO coaSegmentDTO = CoElementDetail.toDTOFromGlTransDetailsSegment(cid, uid, segment);
        CoElementDetail coElementDetail = CoElementDetail.of(cid, uid, coaSegmentDTO);

        coElementDetail.setCompanyId(cid);
        coElementDetail.setCreateBy(uid);
        coElementDetail.setUpdateBy(uid);
        coElementDetail.setStatus(Constants.ENTITY_ACTIVE);
        coElementDetail.setCoElementId(coElement.getId());
        coElementDetail.setTransactionItemId(coElement.getTransactionItemId());
        coElementDetail.setTransactionHeaderId(coElement.getTransactionHeaderId());
        coElementDetail.setType(ConstantsAccounting.CO_ELEMENT_TYPE.CO_ELEMENT.v());
        coElementDetail.setId(SnowflakeId.getInstance().nextId());
        return coElementDetail;
//        coElementDetailRepo.save(coElementDetail);
    }

    private ApTransDetails createTransDetailImport(Long cid, String uid, Integer postingType,
                                                   ApTransDetailDTO item, ApTransHeader apTransHeader) {
        ApTransDetails apTransDetails = ApTransDetails.of(cid, uid, item);
        if (postingType == null || postingType.equals(Constants.TRANSACTION_POSTING_TYPE.common.v())) {

            if (apTransDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {

                if (apTransDetails.getLocalAmount() != null) {
                    if (apTransDetails.getLocalAmount().compareTo(BigDecimal.ZERO) != 0) {
                        apTransDetails.setLocalAmount(apTransDetails.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                    }
                }

                if (apTransDetails.getBaseAmount() != null) {
                    apTransDetails.setBaseAmount(apTransDetails.getBaseAmount().multiply(BigDecimal.valueOf(-1)));
                }
            }

        } else if (postingType.equals(Constants.TRANSACTION_POSTING_TYPE.invert.v())) { //ghi dao

            apTransDetails.setRecordType(apTransDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT) ? Constants.TRANSACTION_RECORD_TYPE_DEBIT : Constants.TRANSACTION_RECORD_TYPE_CREDIT);

            if (apTransDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                apTransDetails.setLocalAmount(apTransDetails.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                apTransDetails.setBaseAmount(apTransDetails.getBaseAmount().multiply(BigDecimal.valueOf(-1)));
            }

        } else if (postingType.equals(Constants.TRANSACTION_POSTING_TYPE.negative.v())) { // ghi am

            if (apTransDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                apTransDetails.setLocalAmount(apTransDetails.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                apTransDetails.setBaseAmount(apTransDetails.getBaseAmount().multiply(BigDecimal.valueOf(-1)));
            }
        }
        apTransDetails.setId(SnowflakeId.getInstance().nextId());
        apTransDetails.setCompanyId(cid);
        apTransDetails.setCreateBy(uid);
        apTransDetails.setUpdateBy(uid);
        apTransDetails.setStatus(Constants.ENTITY_ACTIVE);
        apTransDetails.setVendorId(apTransHeader.getVendorId());
        if (apTransDetails.getReferenceItemId() == null) {
            apTransDetails.setReferenceItemId(apTransDetails.getId());
        }
        return apTransDetails;
    }

    private boolean hasSegment(ApTransDetailDTO item) {
        return item.getSegments() != null && !item.getSegments().isEmpty();
    }

    private void syncFiscalYearId(ApTransHeader apTransHeader, Map<Long, Long> periodFiscalYearMap) {
        if (apTransHeader.getPeriodId() == null) {
            return;
        }
        Long fiscalYearId = periodFiscalYearMap.get(apTransHeader.getPeriodId());
        if (fiscalYearId != null) {
            apTransHeader.setFiscalYearId(fiscalYearId);
        }
    }

    public String generateCode(Long cid, String uid, Instant date) {
        return supportService.generateCode(
                cid, uid,
                ConstantsAccounting.EntityType.gl_trans_header,
                null, date
        );
    }
}
