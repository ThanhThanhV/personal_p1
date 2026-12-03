package com.xdp.erp.accounting.new_feature.service;

import com.xdp.erp.accounting.dto.*;
import com.xdp.erp.accounting.dto.ManagementAccountingDTO;
import com.xdp.erp.accounting.model.*;
import com.xdp.erp.accounting.new_feature.dto.TreasuryDetailsDTO;
import com.xdp.erp.accounting.new_feature.dto.TreasuryHeaderDTO;
import com.xdp.erp.accounting.new_feature.dto.TreasuryPaymentDTO;
import com.xdp.erp.accounting.new_feature.dto.TreasuryTransactionDTO;
import com.xdp.erp.accounting.new_feature.dto.request.CreateApTransHeaderPayment;
import com.xdp.erp.accounting.new_feature.dto.request.CreateArTransHeaderPayment;
import com.xdp.erp.accounting.new_feature.dto.request.CreateGlTransHeaderPayment;
import com.xdp.erp.accounting.new_feature.dto.request.CreateTreasuryHeaderPayment;
import com.xdp.erp.accounting.new_feature.model.*;
import com.xdp.erp.accounting.new_feature.repo.*;
import com.xdp.erp.accounting.repo.CoElementDetailRepo;
import com.xdp.erp.accounting.repo.CoElementRepo;
import com.xdp.erp.accounting.repo.custom.RunningImportRepo;
import com.xdp.erp.accounting.request.CreateApTransHeader;
import com.xdp.erp.accounting.request.CreateArTransHeader;
import com.xdp.erp.accounting.request.importExel.ApTransImport;
import com.xdp.erp.accounting.request.importExel.ArTransImport;
import com.xdp.erp.accounting.request.importExel.GlTransImport;
import com.xdp.erp.accounting.request.importExel.ImportModelResponse;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.service.HeaderClearingService;
import com.xdp.erp.accounting.service.InvoiceService;
import com.xdp.erp.accounting.service.SupportService;
import com.xdp.erp.accounting.share.dto.*;
import com.xdp.erp.accounting.share.dto.GlTransHeaderDTO;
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
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.xdp.erp.accounting.utils.ErrorUtil.errorMessage;

@Service
@RequiredArgsConstructor
@Slf4j
public class TreasuryImportService {

    private final RunningImportRepo runningImportRepo;
    // Công nợ theo hoá đơn: import ghi thẳng bằng JDBC nên phải tính lại header sau khi insert
    private final HeaderClearingService headerClearingService;
    private final TreasuryForecastRepo forecastRepo;
    private final TreasuryPaymentRepo treasuryPaymentRepo;
    private final TreasuryProfileRepo treasuryProfileRepo;
    private final TreasuryHeaderRepo treasuryHeaderRepo;
    private final TreasuryTransactionRepo transactionRepo;
    private final TreasuryDetailsRepo treasuryDetailsRepo;
    private final CoElementRepo coElementRepo;
    private final CoElementDetailRepo coElementDetailRepo;
    private final TransactionPaymentHistoryRepo transactionPaymentHistoryRepo;

    private final ErpMdModuleService erpMdModuleService;
    private final InvoiceService invoiceService;
    private final SupportService supportService;
    private final BankTransactionLinker bankTransactionLinker;


    /**
     * Lưu các phiếu rồi đánh dấu giao dịch ngân hàng đã liên kết (bidv_balance_transaction.treasury_payment_id).
     * Chạy trong transaction của lần import: một giao dịch liên kết lỗi thì cả lần import rollback.
     */
    private void saveAndLinkBankTransactions(Long cid, List<TreasuryPayment> payments, List<Long> bankTransactionIds) {
        treasuryPaymentRepo.saveAll(payments);
        for (int i = 0; i < payments.size(); i++) {
            Long bankTransactionId = bankTransactionIds.get(i);
            if (bankTransactionId != null) {
                TreasuryPayment payment = payments.get(i);
                bankTransactionLinker.link(cid, bankTransactionId, payment.getId(), payment.getTreasuryType());
            }
        }
    }

    /**
     * Kiểm tra giao dịch ngân hàng của một dòng import (nếu có) và không cho hai dòng dùng chung một giao dịch.
     */
    private void validateBankTransaction(Long cid, TreasuryPaymentDTO payment, Set<Long> bankTransactionIdsInFile,
                                         List<String> fieldErrors, List<String> errorMessages) {
        Long bankTransactionId = payment.getBankTransactionId();
        if (bankTransactionId == null) {
            return;
        }
        if (!bankTransactionIdsInFile.add(bankTransactionId)) {
            fieldErrors.add("bankTransactionId");
            errorMessages.add("Giao dịch ngân hàng " + bankTransactionId + " bị dùng cho nhiều dòng trong file");
            return;
        }
        String error = bankTransactionLinker.checkLinkable(cid, bankTransactionId, payment.getTreasuryType());
        if (error != null) {
            fieldErrors.add("bankTransactionId");
            errorMessages.add(error);
        }
    }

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
        // Cùng thứ tự với savedPayments; null = dòng không liên kết giao dịch ngân hàng
        List<Long> bankTransactionIds = new ArrayList<>();
        for (CreateApTransHeader ap : apResults) {
            CreateApTransHeaderPayment request = requestMap.get(ap.getNo());

            if (request == null) {
                continue;
            }

            TreasuryPaymentDTO paymentDTO = request.getTreasuryPayment();
            paymentDTO.setReferenceTransactionId(ap.getId());
            paymentDTO.setReferenceTransaction("AP");
            paymentDTO.setDocumentNumber(ap.getDocumentNumber());
            paymentDTO.setDocDate(ap.getDocDate());

            savedPayments.add(TreasuryPayment.of(cid, uid, paymentDTO));
            bankTransactionIds.add(paymentDTO.getBankTransactionId());

        }

        saveAndLinkBankTransactions(cid, savedPayments, bankTransactionIds);

        return requests;
    }

    public List<CreateArTransHeaderPayment> importPaymentAr(
            Long cid,
            String uid,
            List<CreateArTransHeaderPayment> requests) {

        if (requests == null || requests.isEmpty()) {
            return requests;
        }

        // Map dòng import theo no
        Map<String, CreateArTransHeaderPayment> requestMap = requests.stream()
                .collect(Collectors.toMap(
                        CreateArTransHeaderPayment::getNo,
                        Function.identity()
                ));

        // Import toàn bộ AR một lần
        List<CreateArTransHeader> arRequests = requests.stream()
                .map(CreateArTransHeaderPayment::getCreateArTransHeader)
                .toList();

        // validate + import AR
        List<CreateArTransHeader> arResults = importAr(cid, uid, arRequests);

        // Ghép AR với Payment theo no
        List<TreasuryPayment> savedPayments = new ArrayList<>();
        // Cùng thứ tự với savedPayments; null = dòng không liên kết giao dịch ngân hàng
        List<Long> bankTransactionIds = new ArrayList<>();
        for (CreateArTransHeader ar : arResults) {
            CreateArTransHeaderPayment request = requestMap.get(ar.getNo());

            if (request == null) {
                continue;
            }

            TreasuryPaymentDTO paymentDTO = request.getTreasuryPayment();
            paymentDTO.setReferenceTransactionId(ar.getId());
            paymentDTO.setReferenceTransaction("AR");
            paymentDTO.setDocumentNumber(ar.getDocumentNumber());
            paymentDTO.setDocDate(ar.getDocDate());

            savedPayments.add(TreasuryPayment.of(cid, uid, paymentDTO));
            bankTransactionIds.add(paymentDTO.getBankTransactionId());

        }

        saveAndLinkBankTransactions(cid, savedPayments, bankTransactionIds);

        return requests;
    }

    public List<CreateGlTransHeaderPayment> importPaymentGl(
            Long cid,
            String uid,
            List<CreateGlTransHeaderPayment> requests) {

        if (requests == null || requests.isEmpty()) {
            return requests;
        }

        // Map dòng import theo no
        Map<String, CreateGlTransHeaderPayment> requestMap = requests.stream()
                .collect(Collectors.toMap(
                        CreateGlTransHeaderPayment::getNo,
                        Function.identity()
                ));

        // Import toàn bộ GL một lần
        List<CreateGlTransHeader> glRequests = requests.stream()
                .map(CreateGlTransHeaderPayment::getCreateGlTransHeader)
                .toList();

        // validate + import GL
        List<CreateGlTransHeader> glResults = importGl(cid, uid, glRequests);

        // Ghép GL với Payment theo no
        List<TreasuryPayment> savedPayments = new ArrayList<>();
        // Cùng thứ tự với savedPayments; null = dòng không liên kết giao dịch ngân hàng
        List<Long> bankTransactionIds = new ArrayList<>();
        for (CreateGlTransHeader gl : glResults) {
            CreateGlTransHeaderPayment request = requestMap.get(gl.getNo());

            if (request == null) {
                continue;
            }

            TreasuryPaymentDTO paymentDTO = request.getTreasuryPayment();
            paymentDTO.setReferenceTransactionId(gl.getId());
            paymentDTO.setReferenceTransaction("GL");
            paymentDTO.setDocumentNumber(gl.getDocumentNumber());
            paymentDTO.setDocDate(gl.getDocDate());

            savedPayments.add(TreasuryPayment.of(cid, uid, paymentDTO));
            bankTransactionIds.add(paymentDTO.getBankTransactionId());

        }

        saveAndLinkBankTransactions(cid, savedPayments, bankTransactionIds);

        return requests;
    }

    public List<CreateTreasuryHeaderPayment> importPaymentBorrow(
            Long cid,
            String uid,
            List<CreateTreasuryHeaderPayment> requests) {

        if (requests == null || requests.isEmpty()) {
            return requests;
        }

        // Map dòng import theo no
        Map<String, CreateTreasuryHeaderPayment> requestMap = requests.stream()
                .collect(Collectors.toMap(
                        CreateTreasuryHeaderPayment::getNo,
                        Function.identity()
                ));

        // Import toàn bộ treasury header một lần
        List<TreasuryHeaderDTO> treasuryHeaderRequests = requests.stream()
                .map(CreateTreasuryHeaderPayment::getTreasuryHeader)
                .toList();

        // validate + import treasury header
        List<TreasuryHeaderDTO> treasuryHeaderResults = importTreasuryHeader(cid, uid, treasuryHeaderRequests);

        // Ghép treasury header với Payment theo no
        List<TreasuryPayment> savedPayments = new ArrayList<>();
        // Cùng thứ tự với savedPayments; null = dòng không liên kết giao dịch ngân hàng
        List<Long> bankTransactionIds = new ArrayList<>();
        for (TreasuryHeaderDTO th : treasuryHeaderResults) {
            CreateTreasuryHeaderPayment request = requestMap.get(th.getNo());

            if (request == null) {
                continue;
            }

            TreasuryPaymentDTO paymentDTO = request.getTreasuryPayment();
            paymentDTO.setReferenceTransactionId(th.getId());
            paymentDTO.setReferenceTransaction("TREASURY_HEADER");
            paymentDTO.setDocumentNumber(th.getDocumentNumber());
            paymentDTO.setDocDate(th.getDocDate());

            savedPayments.add(TreasuryPayment.of(cid, uid, paymentDTO));
            bankTransactionIds.add(paymentDTO.getBankTransactionId());

        }

        saveAndLinkBankTransactions(cid, savedPayments, bankTransactionIds);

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
        Set<Long> bankTransactionIdsInFile = new HashSet<>();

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
                validateBankTransaction(cid, payment, bankTransactionIdsInFile, fieldErrors, errorMessages);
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

    public ImportModelResponse<CreateArTransHeaderPayment> validateImportPaymentAR(
            Long cid,
            String uid,
            List<CreateArTransHeaderPayment> requests) {

        if (CollectionUtils.isEmpty(requests)) {
            throw new BusinessException(AppConstants.ValidationCode.data_not_found);
        }

        // 1. Map request tổng hợp theo no
        Map<String, CreateArTransHeaderPayment> requestMap = new HashMap<>();

        for (CreateArTransHeaderPayment request : requests) {
            if (request.getNo() == null || requestMap.putIfAbsent(
                    request.getNo(), request) != null) {
                throw new IllegalArgumentException("Số thứ tự dòng import bị thiếu hoặc trùng: " + request.getNo());
            }
        }

        // 2. Tách danh sách AR
        List<CreateArTransHeader> arRequests = requests.stream()
                .map(CreateArTransHeaderPayment::getCreateArTransHeader)
                .toList();

        // 3. Tái sử dụng validation AP hiện tại
        ImportModelResponse<CreateArTransHeader> arResponse = validateImportAR(cid, uid, arRequests);

        Set<String> invalidArNos = arResponse.getListInvalid().stream()
                .map(CreateArTransHeader::getNo)
                .collect(Collectors.toSet());

        // 4. Tổng hợp kết quả validation cho request Payment + AP
        List<CreateArTransHeaderPayment> listValid = new ArrayList<>();
        List<CreateArTransHeaderPayment> listInvalid = new ArrayList<>();
        Set<Long> bankTransactionIdsInFile = new HashSet<>();

        for (CreateArTransHeaderPayment request : requests) {
            CreateArTransHeader ar = request.getCreateArTransHeader();

            List<String> fieldErrors = new ArrayList<>();
            List<String> errorMessages = new ArrayList<>();

            // Lấy lỗi validation AR
            if (ar.getFieldErrors() != null) {
                fieldErrors.addAll(ar.getFieldErrors());
            }

            if (ar.getErrorMessage() != null) {
                errorMessages.addAll(ar.getErrorMessage());
            }

            // 5. Validate riêng Payment
            TreasuryPaymentDTO payment = request.getTreasuryPayment();

            if (payment == null) {
                fieldErrors.add("treasuryPayment");
                errorMessages.add("Thông tin Payment không được để trống");
            } else {
                validateBankTransaction(cid, payment, bankTransactionIdsInFile, fieldErrors, errorMessages);
            }

            request.setFieldErrors(fieldErrors);
            request.setErrorMessage(errorMessages);

            // Chỉ hợp lệ khi cả AP và Payment đều hợp lệ
            if (!invalidArNos.contains(request.getNo()) && fieldErrors.isEmpty()) {
                listValid.add(request);
            } else {
                listInvalid.add(request);
            }
        }

        ImportModelResponse<CreateArTransHeaderPayment> response = new ImportModelResponse<>();

        response.setListValid(listValid);
        response.setListInvalid(listInvalid);
        response.setListDuplicate(new ArrayList<>());
        response.setCountDuplicate(arResponse.getCountDuplicate());

        return response;
    }

    public ImportModelResponse<CreateGlTransHeaderPayment> validateImportPaymentGL(
            Long cid,
            String uid,
            List<CreateGlTransHeaderPayment> requests) {

        if (CollectionUtils.isEmpty(requests)) {
            throw new BusinessException(AppConstants.ValidationCode.data_not_found);
        }

        // 1. Map request tổng hợp theo no
        Map<String, CreateGlTransHeaderPayment> requestMap = new HashMap<>();

        for (CreateGlTransHeaderPayment request : requests) {
            if (request.getNo() == null || requestMap.putIfAbsent(
                    request.getNo(), request) != null) {
                throw new IllegalArgumentException("Số thứ tự dòng import bị thiếu hoặc trùng: " + request.getNo());
            }
        }

        // 2. Tách danh sách AR
        List<CreateGlTransHeader> glRequests = requests.stream()
                .map(CreateGlTransHeaderPayment::getCreateGlTransHeader)
                .toList();

        // 3. Tái sử dụng validation AP hiện tại
        ImportModelResponse<CreateGlTransHeader> glResponse = validateImportGL(cid, uid, glRequests);

        Set<String> invalidGlNos = glResponse.getListInvalid().stream()
                .map(CreateGlTransHeader::getNo)
                .collect(Collectors.toSet());

        // 4. Tổng hợp kết quả validation cho request Payment + AP
        List<CreateGlTransHeaderPayment> listValid = new ArrayList<>();
        List<CreateGlTransHeaderPayment> listInvalid = new ArrayList<>();
        Set<Long> bankTransactionIdsInFile = new HashSet<>();

        for (CreateGlTransHeaderPayment request : requests) {
            CreateGlTransHeader gl = request.getCreateGlTransHeader();

            List<String> fieldErrors = new ArrayList<>();
            List<String> errorMessages = new ArrayList<>();

            // Lấy lỗi validation GL
            if (gl.getFieldErrors() != null) {
                fieldErrors.addAll(gl.getFieldErrors());
            }

            if (gl.getErrorMessage() != null) {
                errorMessages.addAll(gl.getErrorMessage());
            }

            // 5. Validate riêng Payment
            TreasuryPaymentDTO payment = request.getTreasuryPayment();

            if (payment == null) {
                fieldErrors.add("treasuryPayment");
                errorMessages.add("Thông tin Payment không được để trống");
            } else {
                validateBankTransaction(cid, payment, bankTransactionIdsInFile, fieldErrors, errorMessages);
            }

            request.setFieldErrors(fieldErrors);
            request.setErrorMessage(errorMessages);

            // Chỉ hợp lệ khi cả AP và Payment đều hợp lệ
            if (!invalidGlNos.contains(request.getNo()) && fieldErrors.isEmpty()) {
                listValid.add(request);
            } else {
                listInvalid.add(request);
            }
        }

        ImportModelResponse<CreateGlTransHeaderPayment> response = new ImportModelResponse<>();

        response.setListValid(listValid);
        response.setListInvalid(listInvalid);
        response.setListDuplicate(new ArrayList<>());
        response.setCountDuplicate(glResponse.getCountDuplicate());

        return response;
    }

    public ImportModelResponse<CreateTreasuryHeaderPayment> validateImportPaymentBorrow(
            Long cid,
            String uid,
            List<CreateTreasuryHeaderPayment> requests) {

        if (CollectionUtils.isEmpty(requests)) {
            throw new BusinessException(AppConstants.ValidationCode.data_not_found);
        }

        // 1. Map request tổng hợp theo no
        Map<String, CreateTreasuryHeaderPayment> requestMap = new HashMap<>();

        for (CreateTreasuryHeaderPayment request : requests) {
            if (request.getNo() == null || requestMap.putIfAbsent(
                    request.getNo(), request) != null) {
                throw new IllegalArgumentException("Số thứ tự dòng import bị thiếu hoặc trùng: " + request.getNo());
            }
        }

        // 2. Tách danh sách treasuryHeader
        List<TreasuryHeaderDTO> headerRequests = requests.stream()
                .map(CreateTreasuryHeaderPayment::getTreasuryHeader)
                .toList();

        // 3. Tái sử dụng validation treasury header hiện tại
        ImportModelResponse<TreasuryHeaderDTO> treasuryResponse = validateImportBorrow(cid, uid, headerRequests);

        Set<String> invalidTreasuryNos = treasuryResponse.getListInvalid().stream()
                .map(TreasuryHeaderDTO::getNo)
                .collect(Collectors.toSet());

        // 4. Tổng hợp kết quả validation cho request Payment + AP
        List<CreateTreasuryHeaderPayment> listValid = new ArrayList<>();
        List<CreateTreasuryHeaderPayment> listInvalid = new ArrayList<>();
        Set<Long> bankTransactionIdsInFile = new HashSet<>();

        for (CreateTreasuryHeaderPayment request : requests) {
            TreasuryHeaderDTO treasury = request.getTreasuryHeader();

            List<String> fieldErrors = new ArrayList<>();
            List<String> errorMessages = new ArrayList<>();

            // Lấy lỗi validation GL
            if (treasury.getFieldErrors() != null) {
                fieldErrors.addAll(treasury.getFieldErrors());
            }

            if (treasury.getErrorMessage() != null) {
                errorMessages.addAll(treasury.getErrorMessage());
            }

            // 5. Validate riêng Payment
            TreasuryPaymentDTO payment = request.getTreasuryPayment();

            if (payment == null) {
                fieldErrors.add("treasuryPayment");
                errorMessages.add("Thông tin Payment không được để trống");
            } else {
                validateBankTransaction(cid, payment, bankTransactionIdsInFile, fieldErrors, errorMessages);
            }

            request.setFieldErrors(fieldErrors);
            request.setErrorMessage(errorMessages);

            // Chỉ hợp lệ khi cả AP và Payment đều hợp lệ
            if (!invalidTreasuryNos.contains(request.getNo()) && fieldErrors.isEmpty()) {
                listValid.add(request);
            } else {
                listInvalid.add(request);
            }
        }

        ImportModelResponse<CreateTreasuryHeaderPayment> response = new ImportModelResponse<>();

        response.setListValid(listValid);
        response.setListInvalid(listInvalid);
        response.setListDuplicate(new ArrayList<>());
        response.setCountDuplicate(treasuryResponse.getCountDuplicate());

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

            try {
                erpMdModuleService.validateLeafAccounts(cid, uid, listAccountIds);
            }catch (Exception e){
                valid = false;
                fieldErrs.add("items");
                errMessages.add(MessageContext.getMessage("account_is_not_leaf_account", new Object[]{line}));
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

    public ImportModelResponse<CreateArTransHeader> validateImportAR(Long cid, String uid, List<CreateArTransHeader> requests) {
        if (CollectionUtils.isEmpty(requests)) throw new BusinessException(AppConstants.ValidationCode.data_not_found);
        int line = 1;
        int duplicate = 0;
        List<CreateArTransHeader> listValid = new ArrayList<>();
        List<CreateArTransHeader> listInValid = new ArrayList<>();
        List<CreateArTransHeader> listDuplicate = new ArrayList<>();
        //getBaseCurrency
        ExchangeRateDTO baseExchangeRate = erpMdModuleService.getBaseExchangeRate(cid, uid);
        Set<Long> ListIds = new HashSet<>();
        requests.forEach(request -> {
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
        for (CreateArTransHeader request : requests) {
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
                errMessages.add(MessageContext.getMessage("from_currency_id_is_null", new Object[]{line}));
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

            if (Objects.isNull(request.getDescription())) {
                valid = false;
                fieldErrs.add("description");
                errMessages.add(MessageContext.getMessage("description_is_null", new Object[]{line}));
            }

            if (Objects.isNull(request.getSobId())) {
                valid = false;
                fieldErrs.add("sobId");
                errMessages.add(MessageContext.getMessage("sob_id_is_null", new Object[]{line}));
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

            try {
                erpMdModuleService.validateLeafAccounts(cid, uid, listAccountIds);
            }catch (Exception e){
                valid = false;
                fieldErrs.add("items");
                errMessages.add(MessageContext.getMessage("account_is_not_leaf_account", new Object[]{line}));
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
            for (ArTransDetailsDTO glItem : request.getItems()) {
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
        ImportModelResponse<CreateArTransHeader> response = new ImportModelResponse<>();
        response.setListInvalid(listInValid);
        response.setListValid(listValid);
        response.setListDuplicate(listDuplicate);
        response.setCountDuplicate(duplicate);
        return response;
    }

    public ImportModelResponse<CreateGlTransHeader> validateImportGL(Long cid, String uid, List<CreateGlTransHeader> requests) {
        if (CollectionUtils.isEmpty(requests)) throw new BusinessException(AppConstants.ValidationCode.data_not_found);
        int line = 1;
        int duplicate = 0;
        List<CreateGlTransHeader> listValid = new ArrayList<>();
        List<CreateGlTransHeader> listInValid = new ArrayList<>();
        List<CreateGlTransHeader> listDuplicate = new ArrayList<>();
        //getBaseCurrency
        ExchangeRateDTO baseExchangeRate = erpMdModuleService.getBaseExchangeRate(cid, uid);
        Set<Long> ListIds = new HashSet<>();
        requests.forEach(request -> {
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
        List<ErpAccountDTO> accountDTOList = erpMdModuleService.listAccountByIds(cid, uid, ListIds);
        for (CreateGlTransHeader request : requests) {
            boolean valid = true;
            List<String> fieldErrs = new ArrayList<>();
            List<String> errMessages = new ArrayList<>();
            if (Objects.isNull(request.getTransactionTypeId())) {
                valid = false;
                fieldErrs.add("transactionTypeId");
                errMessages.add(MessageContext.getMessage("transaction_type_id_is_null", new Object[]{line}));
            }

            if (Objects.isNull(request.getCurrencyId())) {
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

            if (Objects.isNull(request.getSobId())) {
                valid = false;
                fieldErrs.add("sobId");
                errMessages.add(MessageContext.getMessage("sob_id_is_null", new Object[]{line}));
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
            //funcTypeId
            if (Objects.isNull(request.getFuncType())) {
                valid = false;
                fieldErrs.add("funcType");
                errMessages.add(MessageContext.getMessage("func_type_id_is_null", new Object[]{line}));
            } else {
                if (!request.getFuncType().equals(Constants.FUNC_TYPE.gl.v()) && Objects.isNull(request.getFuncId())) {
                    valid = false;
                    fieldErrs.add("funcType");
                    errMessages.add(MessageContext.getMessage("func_id_is_not_null", new Object[]{line}));
                }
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
            //DocumentNumberRoot
            if (Objects.nonNull(request.getDocumentNumberRoot())) {
                if (Objects.isNull(request.getEditFromId())) {
                    valid = false;
                    fieldErrs.add("editFromId");
                    errMessages.add(MessageContext.getMessage("edit_from_id_is_null", new Object[]{line}));
                }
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

            try {
                erpMdModuleService.validateLeafAccounts(cid, uid, listAccountIds);
            }catch (Exception e){
                valid = false;
                fieldErrs.add("items");
                errMessages.add(MessageContext.getMessage("account_is_not_leaf_account", new Object[]{line}));
            }

            List<ErpAccountDTO> accountIds = accountDTOList.stream()
                    .filter(account -> listAccountIds.contains(account.getId()))
                    .toList();

            for (var accountId : accountIds) {
                if (accountId.getReconAccountType() != null && request.getFuncType() == 0) {
                    //throw new BusinessException(Constants.ValidationCode.recon_account_is_not_posting);
                    valid = false;
                    fieldErrs.add("items");
                    errMessages.add(MessageContext.getMessage(Constants.ValidationCode.recon_account_is_not_posting.getMsg(), new Object[]{line}));
                }

                if (accountId.getCurrencyId().equals(baseExchangeRate.getFromCurrency())) {
                    continue;
                } else {
                    if (accountId.getCurrencyId().equals(request.getCurrencyId())) {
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
            for (GlTransDetailsDTO glItem : request.getItems()) {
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
        ImportModelResponse<CreateGlTransHeader> response = new ImportModelResponse<>();
        response.setListInvalid(listInValid);
        response.setListValid(listValid);
        response.setListDuplicate(listDuplicate);
        response.setCountDuplicate(duplicate);
        return response;
    }

    public ImportModelResponse<TreasuryHeaderDTO> validateImportBorrow(Long cid, String uid, List<TreasuryHeaderDTO> requests) {
        if (CollectionUtils.isEmpty(requests)) throw new BusinessException(AppConstants.ValidationCode.data_not_found);
        int line = 1;
        int duplicate = 0;
        List<TreasuryHeaderDTO> listValid = new ArrayList<>();
        List<TreasuryHeaderDTO> listInValid = new ArrayList<>();
        List<TreasuryHeaderDTO> listDuplicate = new ArrayList<>();
        //getBaseCurrency
        ExchangeRateDTO baseExchangeRate = erpMdModuleService.getBaseExchangeRate(cid, uid);
        Set<Long> ListIds = new HashSet<>();
        requests.forEach(request -> {
            if (request.getTreasuryDetails() != null && !request.getTreasuryDetails().isEmpty()) {
                for (var item : request.getTreasuryDetails()) {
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
        List<ErpAccountDTO> accountDTOList = erpMdModuleService.listAccountByIds(cid, uid, ListIds);

        Set<String> transactionCodes = getTransactionCodes(requests);
        Map<String, TreasuryTransaction> transactionByCode = new HashMap<>();

        if (!transactionCodes.isEmpty()) {
            List<TreasuryTransaction> transactions = transactionRepo.findByCompanyIdAndCodeIn(cid, transactionCodes);

            transactionByCode = transactions.stream()
                    .filter(transaction -> transaction.getCode() != null)
                    .collect(Collectors.toMap(
                            TreasuryTransaction::getCode,
                            Function.identity(),
                            (existing, replacement) -> existing
                    ));
        }

        Set<String> existingTransactionCodes = transactionByCode.keySet();
        for (TreasuryHeaderDTO request : requests) {
            boolean valid = true;
            List<String> fieldErrs = new ArrayList<>();
            List<String> errMessages = new ArrayList<>();
            if (Objects.isNull(request.getTransactionTypeId())) {
                valid = false;
                fieldErrs.add("transactionTypeId");
                errMessages.add(MessageContext.getMessage("transaction_type_id_is_null", new Object[]{line}));
            }

            if (Objects.isNull(request.getCurrencyId())) {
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

            if (Objects.isNull(request.getSobId())) {
                valid = false;
                fieldErrs.add("sobId");
                errMessages.add(MessageContext.getMessage("sob_id_is_null", new Object[]{line}));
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

            // validate detail
            // validate detail
            List<TreasuryDetailsDTO> details = request.getTreasuryDetails();

            if (details == null || details.isEmpty()) {
                valid = false;
                fieldErrs.add("items");
                errMessages.add(MessageContext.getMessage("account_id_is_null", new Object[]{line}));
            } else {
                Set<Long> listAccountIds = new HashSet<>();

                BigDecimal debit = BigDecimal.ZERO;
                BigDecimal credit = BigDecimal.ZERO;

                boolean hasDebit = false;
                boolean hasCredit = false;

                for (TreasuryDetailsDTO item : details) {

                    String transactionCode = item.getTransactionCode();

                    if (transactionCode == null || transactionCode.isBlank()) {
                        valid = false;
                        fieldErrs.add("transactionCode");
                        errMessages.add(MessageContext.getMessage("transaction_code_must_not_be_null", new Object[]{line}));
                    } else if (Objects.equals(
                            item.getRecordType(),
                            Constants.TRANSACTION_RECORD_TYPE_DEBIT)
                            && !existingTransactionCodes.contains(transactionCode.trim())) {

                        valid = false;
                        fieldErrs.add("transactionCode");
                        errMessages.add(MessageContext.getMessage("transaction_code_not_found", new Object[]{line, transactionCode}));
                    }

                    // Validate description
                    if (item.getDescription() == null) {
                        valid = false;
                        fieldErrs.add("description");
                        errMessages.add(MessageContext.getMessage("description_must_not_be_null", new Object[]{line}));
                    }

                    // Validate accountId
                    Long accountId = item.getAccountId();
                    if (accountId == null) {
                        valid = false;
                        fieldErrs.add("items");
                        errMessages.add(MessageContext.getMessage("account_id_is_null", new Object[]{line}));
                    } else {
                        listAccountIds.add(accountId);
                    }

                    // Validate segments
                    if (accountId != null
                            && accountIdList.contains(accountId)
                            && (item.getSegments() == null
                            || item.getSegments().isEmpty())) {
                        valid = false;
                        fieldErrs.add("items");
                        errMessages.add(MessageContext.getMessage("segment_is_null", new Object[]{line}));
                    }

                    // Validate recordType và tính tổng Nợ/Có
                    Integer recordType = item.getRecordType();
                    BigDecimal amount = item.getLocalAmount();

                    if (Objects.equals(recordType, Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {

                        hasDebit = true;

                        if (amount != null) {
                            debit = debit.add(amount);
                        }

                    } else if (Objects.equals(recordType, Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {

                        hasCredit = true;

                        if (amount != null) {
                            credit = credit.add(amount);
                        }

                    } else {
                        valid = false;
                        fieldErrs.add("items");
                        errMessages.add(MessageContext.getMessage("record_type_invalid", new Object[]{line}));
                    }
                }

                try {
                    erpMdModuleService.validateLeafAccounts(cid, uid, listAccountIds);
                }catch (Exception e){
                    valid = false;
                    fieldErrs.add("items");
                    errMessages.add(MessageContext.getMessage("account_is_not_leaf_account", new Object[]{line}));
                }

                // Validate phải có ít nhất một dòng Nợ và một dòng Có
                if (!hasDebit || !hasCredit) {
                    valid = false;
                    fieldErrs.add("items");
                    errMessages.add(MessageContext.getMessage("debit_credit_required", new Object[]{line}));
                }

                // Validate tổng Nợ = tổng Có
                if (debit.abs().compareTo(credit.abs()) != 0) {
                    valid = false;
                    fieldErrs.add("items");
                    errMessages.add(MessageContext.getMessage("debit_and_credit_not_equal", new Object[]{line}));
                }

                // Validate account
                List<ErpAccountDTO> accountIds = accountDTOList.stream()
                        .filter(account -> listAccountIds.contains(account.getId()))
                        .toList();

                for (var account : accountIds) {
                    Long accountCurrencyId = account.getCurrencyId();

                    if (Objects.equals(
                            accountCurrencyId,
                            baseExchangeRate.getFromCurrency())
                            || Objects.equals(
                            accountCurrencyId,
                            request.getCurrencyId())) {
                        continue;
                    }

                    valid = false;
                    fieldErrs.add("items");
                    errMessages.add(MessageContext.getMessage("currency-account-not-equals-currency-transaction", new Object[]{line}));
                    break;
                }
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

        ImportModelResponse<TreasuryHeaderDTO> response = new ImportModelResponse<>();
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
        headerClearingService.recalcHeadersSafely(cid, uid, HeaderClearingService.Module.AP,
                apTransHeaders.stream().map(ApTransHeader::getId).filter(Objects::nonNull).toList());
        return requests;
    }

    public List<CreateArTransHeader> importAr(Long cid, String uid, List<CreateArTransHeader> requests) {
        ImportModelResponse<CreateArTransHeader> result = validateImportAR(cid, uid, requests);
        if (result.getListInvalid() != null && !result.getListInvalid().isEmpty()) {
            throw new BusinessException(Constants.ValidationCode.data_invalid);
        }
        List<ArTransHeaderDTO> results = new ArrayList<>();
        List<ArTransHeader> savedHeaders = new ArrayList<>();
        List<ArTransDetails> savedDetails = new ArrayList<>();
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
                .map(CreateArTransHeader::getPeriodId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        Map<Long, Long> periodFiscalYearMap = periodIds.isEmpty() ? Collections.emptyMap()
                : erpMdModuleService.listPeriodByIds(cid, uid, periodIds).stream()
                .filter(p -> p.getId() != null && p.getFiscalYearId() != null)
                .collect(Collectors.toMap(PeriodDTO::getId, PeriodDTO::getFiscalYearId, (a, b) -> a));
        for (CreateArTransHeader request : requests) {
            request.setSalePersonId(salePersonId);
            ArTransImport arByImport = createArByImport(cid, uid, request, periodFiscalYearMap);
            ArTransHeader arTransHeader = arByImport.getArTransHeader();
            if (arTransHeader != null) {
                savedHeaders.add(arTransHeader);
            }
            List<ArTransDetails> arTransDetails = arByImport.getArTransDetails();
            if (arTransDetails != null && !arTransDetails.isEmpty()) {
                savedDetails.addAll(arTransDetails);
            }
            List<CoElement> coElements = arByImport.getSavedCoElements();
            if (coElements != null && !coElements.isEmpty()) {
                savedCoElements.addAll(coElements);
            }
            List<CoElementDetail> coElementDetails = arByImport.getSavedCoElementDetails();
            if (coElementDetails != null && !coElementDetails.isEmpty()) {
                savedCoElementDetails.addAll(coElementDetails);
            }
        }
        List<ArTransHeader> arTransHeaders = runningImportRepo.insertArTransHeader(cid, uid, savedHeaders);
        List<ArTransDetails> arTransDetails = runningImportRepo.insertArTransDetails(cid, uid, savedDetails);
        List<CoElement> coElements = runningImportRepo.insertOrUpdateCoElement(cid, uid, savedCoElements);
        List<CoElementDetail> coElementDetails = runningImportRepo.insertOrUpdateCoElementDetail(cid, uid, savedCoElementDetails);
        headerClearingService.recalcHeadersSafely(cid, uid, HeaderClearingService.Module.AR,
                arTransHeaders.stream().map(ArTransHeader::getId).filter(Objects::nonNull).toList());
        return requests;
    }

    public List<CreateGlTransHeader> importGl(Long cid, String uid, List<CreateGlTransHeader> requests) {
        ImportModelResponse<CreateGlTransHeader> result = validateImportGL(cid, uid, requests);
        if (result.getListInvalid() != null && !result.getListInvalid().isEmpty()) {
            throw new BusinessException(Constants.ValidationCode.data_invalid);
        }
        List<GlTransHeaderDTO> results = new ArrayList<>();
        List<GlTransHeader> savedHeaders = new ArrayList<>();
        List<GlTransDetails> savedDetails = new ArrayList<>();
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
                .map(CreateGlTransHeader::getPeriodId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        Map<Long, Long> periodFiscalYearMap = periodIds.isEmpty() ? Collections.emptyMap()
                : erpMdModuleService.listPeriodByIds(cid, uid, periodIds).stream()
                .filter(p -> p.getId() != null && p.getFiscalYearId() != null)
                .collect(Collectors.toMap(PeriodDTO::getId, PeriodDTO::getFiscalYearId, (a, b) -> a));
        for (CreateGlTransHeader request : requests) {
            request.setSalePersonId(salePersonId);
            GlTransImport glByImport = createGLByImport(cid, uid, request, false, periodFiscalYearMap);
            GlTransHeader glTransHeader = glByImport.getGlTransHeader();
            if (glTransHeader != null) {
                savedHeaders.add(glTransHeader);
            }
            List<GlTransDetails> glTransDetails = glByImport.getGlTransDetails();
            if (glTransDetails != null && !glTransDetails.isEmpty()) {
                savedDetails.addAll(glTransDetails);
            }
            List<CoElement> coElements = glByImport.getSavedCoElements();
            if (coElements != null && !coElements.isEmpty()) {
                savedCoElements.addAll(coElements);
            }
            List<CoElementDetail> coElementDetails = glByImport.getSavedCoElementDetails();
            if (coElementDetails != null && !coElementDetails.isEmpty()) {
                savedCoElementDetails.addAll(coElementDetails);
            }
        }
        List<GlTransHeader> glTransHeaders = runningImportRepo.insertOrUpdateGlTrans(cid, uid, savedHeaders);
        List<GlTransDetails> glTransDetails = runningImportRepo.insertOrUpdateGlTransDetails(cid, uid, savedDetails);
        List<CoElement> coElements = runningImportRepo.insertOrUpdateCoElement(cid, uid, savedCoElements);
        List<CoElementDetail> coElementDetails = runningImportRepo.insertOrUpdateCoElementDetail(cid, uid, savedCoElementDetails);
        return requests;
    }

    public List<TreasuryHeaderDTO> importTreasuryHeader(Long cid, String uid, List<TreasuryHeaderDTO> requests){
        ImportModelResponse<TreasuryHeaderDTO> valid = validateImportBorrow(cid, uid, requests);
        if (valid.getListInvalid() != null && !valid.getListInvalid().isEmpty()) {
            throw new BusinessException(Constants.ValidationCode.data_invalid);
        }

        // Enrich giao dịch và số tiền thanh toán cho từng header trước khi save.
        enrichTransactionsForImport(cid, requests);

        List<TreasuryHeaderDTO> results = new ArrayList<>();
        List<TreasuryHeader> headersToSave = new ArrayList<>();
        List<TreasuryDetails> detailsToSave = new ArrayList<>();
        if (!requests.isEmpty()){
            Set<Long> profileIds = requests.stream()
                    .map(TreasuryHeaderDTO::getTreasuryProfileId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());

            Map<Long, TreasuryProfile> profileMap = treasuryProfileRepo.findByCompanyIdAndStatusAndIdIn(
                            cid, Constants.ENTITY_ACTIVE, profileIds)
                    .stream()
                    .collect(Collectors.toMap(
                            TreasuryProfile::getId,
                            Function.identity()));

            for (TreasuryHeaderDTO request : requests){
                TreasuryProfile profile = profileMap.get(request.getTreasuryProfileId());
                if (profile == null) {
                    throw new BusinessException(Constants.ValidationCode.treasury_profile_not_found);
                }

                request.setCashflowTypeId(profile.getCashflowTypeId());
                request.setExchangeRate(profile.getExchangeRate());
                request.setExchangeRateTypeId(profile.getExchangeRateTypeId());
                request.setExchangeRateType(profile.getExchangeRateType());
                TreasuryHeader header = createHeaderByImport(cid, uid, request);
                headersToSave.add(header);
                applyPostingType(request.getTreasuryDetails(), header.getPostingType());
                List<TreasuryDetails> details = createDetailsByImport(cid, uid, header, request);
                detailsToSave.addAll(details);
                processSegments(cid, uid, request.getTreasuryDetails(), details);
                TreasuryHeaderDTO result = TreasuryHeader.toDTO(header);
                result.setTreasuryDetails(TreasuryDetails.toDTOList(details));
                result.setNo(request.getNo());
                results.add(result);
                createTreasuryHistories(
                        cid,
                        uid,
                        request.getTreasuryTransactionDTOS(),
                        header.getTreasuryProfileId(),
                        header.getId(),
                        header.getCancelFromId(),
                        header.getTransDocType());
            }
        }

        treasuryHeaderRepo.saveAll(headersToSave);
        treasuryDetailsRepo.saveAll(detailsToSave);
        return results;
    }

    private Set<String> getTransactionCodes(List<TreasuryHeaderDTO> requests){
        Set<String> transactionCodes = new HashSet<>();

        for (TreasuryHeaderDTO header : requests) {
            List<TreasuryDetailsDTO> details = header.getTreasuryDetails();

            if (CollectionUtils.isEmpty(details)) {
                continue;
            }

            for (TreasuryDetailsDTO detail : details) {
                if (!Objects.equals(
                        detail.getRecordType(),
                        Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                    continue;
                }

                String code = detail.getTransactionCode();

                if (code != null && !code.isBlank()) {
                    transactionCodes.add(code);
                }
            }
        }
        return transactionCodes;
    }

    private void enrichTransactionsForImport(
            Long cid,
            List<TreasuryHeaderDTO> requests) {

        if (CollectionUtils.isEmpty(requests)) {
            return;
        }

        // Thu thập tất cả mã giao dịch từ các dòng Nợ.
        Set<String> transactionCodes = getTransactionCodes(requests);

        if (transactionCodes.isEmpty()) {
            return;
        }

        // Query giao dịch một lần.
        List<TreasuryTransaction> transactions = transactionRepo.findByCompanyIdAndCodeIn(cid, transactionCodes);

        Map<String, TreasuryTransaction> transactionByCode = transactions.stream()
                        .collect(Collectors.toMap(
                                TreasuryTransaction::getCode,
                                Function.identity(),
                                (existing, replacement) -> existing));

        // Enrich riêng từng header, không cộng chéo giữa các header.
        for (TreasuryHeaderDTO header : requests) {
            List<TreasuryDetailsDTO> details = header.getTreasuryDetails();

            if (CollectionUtils.isEmpty(details)) {
                continue;
            }

            Map<String, BigDecimal> paymentMap = new LinkedHashMap<>();

            for (TreasuryDetailsDTO detail : details) {
                if (!Objects.equals(
                        detail.getRecordType(),
                        Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                    continue;
                }

                String code = detail.getTransactionCode();
                BigDecimal amount = detail.getLocalAmount();

                if (code == null || code.isBlank() || amount == null) {
                    continue;
                }

                TreasuryTransaction transaction = transactionByCode.get(code);

                if (transaction == null) {
                    throw new BusinessException(Constants.ValidationCode.data_invalid);
                }

                // Cộng tiền theo mã giao dịch trong header hiện tại.
                paymentMap.merge(code, amount, BigDecimal::add);
            }

            // Tạo lại danh sách giao dịch của header từ paymentMap.
            List<TreasuryTransactionDTO> transactionDTOs = new ArrayList<>();

            for (Map.Entry<String, BigDecimal> entry : paymentMap.entrySet()) {
                TreasuryTransaction transaction = transactionByCode.get(entry.getKey());

                TreasuryTransactionDTO dto = TreasuryTransaction.toDTO(transaction);
                dto.setPayAmount(entry.getValue());
                transactionDTOs.add(dto);
            }

            header.setTreasuryTransactionDTOS(transactionDTOs);
        }
    }


    @Transactional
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
        request.setDocumentNumber(apTransHeader.getDocumentNumber());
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

    @Transactional
    public ArTransImport createArByImport(Long cid, String uid, CreateArTransHeader request, Map<Long, Long> periodFiscalYearMap) {
        ArTransImport mapResult = new ArTransImport();
        List<ArTransDetails> listDetails = new ArrayList<>();
        ArTransHeader arTransHeader = ArTransHeader.of(cid, uid, request);
        arTransHeader.setId(null);
        arTransHeader.setCompanyId(cid);
        arTransHeader.setCreateBy(uid);
        arTransHeader.setUpdateBy(uid);
        arTransHeader.setStatus(Constants.ENTITY_ACTIVE);
        arTransHeader.setType("AR");
        syncFiscalYearId(arTransHeader, periodFiscalYearMap);
        arTransHeader.setId(SnowflakeId.getInstance().nextId());
        request.setId(arTransHeader.getId());
        if (request.getBaseLineDate() != null) {
            arTransHeader.setBaseLineDate(request.getBaseLineDate());
        }
        if (request.getTermId() != null) {
            arTransHeader.setTermId(request.getTermId());
            // Lay du lieu Dieu khoan thanh toan Map theo ID
            Map<Long, TermDTO> termDTOByMap = CommonDataUtils.getTermDTOByMap(cid, uid, org.apache.commons.lang3.StringUtils.EMPTY);
            TermDTO termDTO = termDTOByMap.getOrDefault(request.getTermId(), new TermDTO());
            if (request.getBaseLineDate() != null) {
                arTransHeader.setBaseLineDate(
                        request.getBaseLineDate()
                );
                Instant baseDate =
                        request.getBaseLineDate();

                Instant newDate = baseDate.plus(
                        Math.toIntExact(termDTO.getTerm()),
                        ChronoUnit.DAYS
                );
                // set due date
                arTransHeader.setDueDate(newDate);
            }
        }
        if (request.getInternalUnit() != null) {
            arTransHeader.setInternalTransaction(1);
            arTransHeader.setInternalUnit(request.getInternalUnit());
        }
        //create invoiceFormatLog
        if (request.getDocumentNumber() == null || request.getDocumentNumber().isEmpty()) {
            String documentNumber = generateCode(cid, uid, arTransHeader.getPostingDate());
            arTransHeader.setDocumentNumber(documentNumber);
        }
        request.setDocumentNumber(arTransHeader.getDocumentNumber());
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

        for (ErpAccountDTO ErpAccountDTO : listAccountByType) {
            if (ErpAccountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_REVENUE_COST)) {
                accountsRevenueCost.add(ErpAccountDTO.getId());
            }
            if (ErpAccountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_BALANCE_SHEET)) {
                accountsBalanceSheet.add(ErpAccountDTO.getId());
            }
            if (ErpAccountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_EXPENSE_ITEM)) {
                accountsExpense.add(ErpAccountDTO.getId());
            }
        }
        //insert invoice
        var resultInvoice = new InvoiceDTO();
        if (request.getInvoiceDate() != null) {
            var invoiceDTO = new InvoiceDTO();
            invoiceDTO.setTransHeaderId(arTransHeader.getId());
            invoiceDTO.setInvoiceFormat(request.getInvoiceFormat());
            invoiceDTO.setInvoiceNumber(request.getInvoiceNo());
            invoiceDTO.setPartnerIssueId(request.getPartnerIssueId());
            invoiceDTO.setInvoiceSign(request.getInvoiceSign());
            invoiceDTO.setUrl(request.getUrl());
            invoiceDTO.setInvoiceDate(request.getInvoiceDate());
            invoiceDTO.setTaxType(Constants.TAX_TYPE.output.v());
            invoiceDTO.setPostingDate(request.getPostingDate());
            invoiceDTO.setSrcApp(Constants.MODULE_ID.AR.v());
            resultInvoice = invoiceService.create(cid, uid, invoiceDTO);
        }
        List<CoElement> savedCoElements = new ArrayList<>();
        List<CoElementDetail> savedCoElementDetails = new ArrayList<>();
        //end invoice
        for (ArTransDetailsDTO item : request.getItems()) {
            CoElement coElement;
            List<CoElementDetail> savedCoElementDetailList = new ArrayList<>();
            item.setArTransHeaderId(arTransHeader.getId());
            if (resultInvoice != null) {
                item.setInvoiceId(resultInvoice.getId());
            }
            ArTransDetails arTransDetails = createTransDetailImport(cid, uid, request.getPostingType(), item, arTransHeader);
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
        mapResult.setArTransHeader(arTransHeader);
        mapResult.setArTransDetails(listDetails);
        mapResult.setSavedCoElements(savedCoElements);
        mapResult.setSavedCoElementDetails(savedCoElementDetails);
        return mapResult;
    }

    @Transactional
    public GlTransImport createGLByImport(Long cid, String uid, CreateGlTransHeader request, boolean postFm, Map<Long, Long> periodFiscalYearMap) {
        GlTransImport mapResult = new GlTransImport();
        List<GlTransDetails> listDetails = new ArrayList<>();
        GlTransHeader glTransHeader = GlTransHeader.of(cid, uid, request);

        if (request.getTransactionStage() == null) {
            request.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.draft.v());
        }
        glTransHeader.setId(null);
        glTransHeader.setCompanyId(cid);
        glTransHeader.setCreateBy(uid);
        glTransHeader.setUpdateBy(uid);
        glTransHeader.setStatus(Constants.ENTITY_ACTIVE);
        glTransHeader.setType("GL");
        glTransHeader.setId(SnowflakeId.getInstance().nextId());
        request.setId(glTransHeader.getId());
        syncFiscalYearId(glTransHeader, periodFiscalYearMap);
        //funcID
        // off_balance tự self-reference funcId = chính id header, giống gl (không có module/chứng từ
        // gốc nào khác để tham chiếu).
        if (glTransHeader.getFuncType().equals(Constants.FUNC_TYPE.gl.v())
                || glTransHeader.getFuncType().equals(Constants.FUNC_TYPE.off_balance.v())) {
            glTransHeader.setFuncId(glTransHeader.getId());
        }

        //create invoiceFormatLog
        if (request.getDocumentNumber() == null || request.getDocumentNumber().isEmpty()) {
            String documentNumber = generateCode(cid, uid, glTransHeader.getPostingDate());
            glTransHeader.setDocumentNumber(documentNumber);
        }
        request.setDocumentNumber(glTransHeader.getDocumentNumber());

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

        for (ErpAccountDTO accountDTO : listAccountByType) {
            if (accountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_REVENUE_COST)) {
                accountsRevenueCost.add(accountDTO.getId());
            }
            if (accountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_BALANCE_SHEET)) {
                accountsBalanceSheet.add(accountDTO.getId());
            }
            if (accountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_EXPENSE_ITEM)) {
                accountsExpense.add(accountDTO.getId());
            }
        }
        List<CoElement> savedCoElements = new ArrayList<>();
        List<CoElementDetail> savedCoElementDetails = new ArrayList<>();

        for (GlTransDetailsDTO item : request.getItems()) {
            CoElement coElement;
            List<CoElementDetail> savedCoElementDetailList = new ArrayList<>();
            item.setGlTransHeaderId(glTransHeader.getId());
            GlTransDetails glTransDetails = createTransDetailImport(cid, uid, request.getPostingType(), item, glTransHeader);
            item.setId(glTransDetails.getId());
            listDetails.add(glTransDetails);
            if (hasSegment(item)) {
                //create coElement
                item.setId(glTransDetails.getId());
                coElement = createCoElementImport(cid, uid, item, accountsRevenueCost, accountsExpense, savedCoElementDetailList);
                savedCoElements.add(coElement);
                savedCoElementDetails.addAll(savedCoElementDetailList);
            }
        }
        mapResult.setGlTransHeader(glTransHeader);
        mapResult.setGlTransDetails(listDetails);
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
        // Không lọc theo loại tài khoản: FE gửi segment nào thì lưu CoElement cho dòng đó.
        coElement.setTransactionItemId(item.getId());
        List<GlTransDetailsSegmentDTO> segments = item.getSegments();
        if (segments != null && !segments.isEmpty()) {
            for (GlTransDetailsSegmentDTO segment : segments) {
                CoElementDetail coElementDetail;
                coElementDetail = createCoElementDetailImport(cid, uid, segment, coElement);
                savedCoElementDetails.add(coElementDetail);
            }
        }
        return coElement;
    }

    private CoElement createCoElementImport(Long cid, String uid, ArTransDetailsDTO item, List<Long> accountsRevenueCost, List<Long> accountsExpense
            , List<CoElementDetail> savedCoElementDetails) {
        CoElementDTO coElementDTO = CoElement.toDTOFromArDetailsDTO(cid, uid, item);
        CoElement coElement = CoElement.of(cid, uid, coElementDTO);

        coElement.setCompanyId(cid);
        coElement.setCreateBy(uid);
        coElement.setUpdateBy(uid);
        coElement.setStatus(Constants.ENTITY_ACTIVE);
        coElement.setId(SnowflakeId.getInstance().nextId());
        // Không lọc theo loại tài khoản: FE gửi segment nào thì lưu CoElement cho dòng đó.
        coElement.setTransactionItemId(item.getId());
        List<GlTransDetailsSegmentDTO> segments = item.getSegments();
        if (segments != null && !segments.isEmpty()) {
            for (GlTransDetailsSegmentDTO segment : segments) {
                CoElementDetail coElementDetail;
                coElementDetail = createCoElementDetailImport(cid, uid, segment, coElement);
                savedCoElementDetails.add(coElementDetail);
            }
        }
        return coElement;
    }

    private CoElement createCoElementImport(Long cid, String uid, GlTransDetailsDTO item, List<Long> accountsRevenueCost, List<Long> accountsExpense
            , List<CoElementDetail> savedCoElementDetails) {
        CoElementDTO coElementDTO = CoElement.toDTOFromTransDetailsDTO(cid, uid, item);
        CoElement coElement = CoElement.of(cid, uid, coElementDTO);

        coElement.setCompanyId(cid);
        coElement.setCreateBy(uid);
        coElement.setUpdateBy(uid);
        coElement.setStatus(Constants.ENTITY_ACTIVE);
        coElement.setId(SnowflakeId.getInstance().nextId());
        // Không lọc theo loại tài khoản: FE gửi segment nào thì lưu CoElement cho dòng đó.
        coElement.setTransactionItemId(item.getId());
        List<GlTransDetailsSegmentDTO> segments = item.getSegments();
        if (segments != null && !segments.isEmpty()) {
            for (GlTransDetailsSegmentDTO segment : segments) {
                CoElementDetail coElementDetail;
                coElementDetail = createCoElementDetailImport(cid, uid, segment, coElement);
                savedCoElementDetails.add(coElementDetail);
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

    private ArTransDetails createTransDetailImport(Long cid, String uid, Integer postingType,
                                                   ArTransDetailsDTO item, ArTransHeader arTransHeader) {
        ArTransDetails arTransDetails = ArTransDetails.of(cid, uid, item);

        if (postingType == null || postingType.equals(Constants.TRANSACTION_POSTING_TYPE.common.v())) {

            if (arTransDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {

                if (arTransDetails.getLocalAmount() != null) {
                    if (arTransDetails.getLocalAmount().compareTo(BigDecimal.ZERO) != 0) {
                        arTransDetails.setLocalAmount(arTransDetails.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                    }
                }

                if (arTransDetails.getBaseAmount() != null) {
                    arTransDetails.setBaseAmount(arTransDetails.getBaseAmount().multiply(BigDecimal.valueOf(-1)));
                }
            }

        } else if (postingType.equals(Constants.TRANSACTION_POSTING_TYPE.invert.v())) { //ghi dao

            arTransDetails.setRecordType(arTransDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT) ? Constants.TRANSACTION_RECORD_TYPE_DEBIT : Constants.TRANSACTION_RECORD_TYPE_CREDIT);

            if (arTransDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                arTransDetails.setLocalAmount(arTransDetails.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                arTransDetails.setBaseAmount(arTransDetails.getBaseAmount().multiply(BigDecimal.valueOf(-1)));
            }

        } else if (postingType.equals(Constants.TRANSACTION_POSTING_TYPE.negative.v())) { // ghi am

            if (arTransDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                arTransDetails.setLocalAmount(arTransDetails.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                arTransDetails.setBaseAmount(arTransDetails.getBaseAmount().multiply(BigDecimal.valueOf(-1)));
            }
        }
        arTransDetails.setId(SnowflakeId.getInstance().nextId());
        arTransDetails.setCompanyId(cid);
        arTransDetails.setCreateBy(uid);
        arTransDetails.setUpdateBy(uid);
        arTransDetails.setStatus(Constants.ENTITY_ACTIVE);
        arTransDetails.setCustomerId(arTransHeader.getCustomerId());
        if (arTransDetails.getReferenceItemId() == null) {
            arTransDetails.setReferenceItemId(arTransDetails.getId());
        }
        return arTransDetails;
    }

    private GlTransDetails createTransDetailImport(Long cid, String uid, Integer postingType,
                                                   GlTransDetailsDTO item, GlTransHeader glTransHeader) {
        GlTransDetails glTransDetails = GlTransDetails.of(cid, uid, item);

        if ((postingType == null || postingType.equals(Constants.TRANSACTION_POSTING_TYPE.common.v())) && glTransHeader.getModuleId().equals(Constants.MODULE_ID.GL.v())) {
            if (glTransDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                if (glTransDetails.getLocalAmount() != null && glTransDetails.getLocalAmount().compareTo(BigDecimal.ZERO) > 0) {
                    glTransDetails.setLocalAmount(glTransDetails.getLocalAmount().negate());
                }
                if (glTransDetails.getTransactionAmount() != null && glTransDetails.getTransactionAmount().compareTo(BigDecimal.ZERO) > 0) {
                    glTransDetails.setTransactionAmount(glTransDetails.getTransactionAmount().negate());
                }
            } else if (glTransDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                if (glTransDetails.getLocalAmount() != null && glTransDetails.getLocalAmount().compareTo(BigDecimal.ZERO) < 0) {
                    glTransDetails.setLocalAmount(glTransDetails.getLocalAmount().negate());
                }
                if (glTransDetails.getTransactionAmount() != null && glTransDetails.getTransactionAmount().compareTo(BigDecimal.ZERO) < 0) {
                    glTransDetails.setTransactionAmount(glTransDetails.getTransactionAmount().negate());
                }
            }
        } else if (postingType.equals(Constants.TRANSACTION_POSTING_TYPE.invert.v()) && glTransHeader.getModuleId().equals(Constants.MODULE_ID.GL.v())) { //ghi dao
            //RecordType 1 -> 2 || RecordType 2 -> 1
            if (glTransDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                glTransDetails.setRecordType(Constants.TRANSACTION_RECORD_TYPE_CREDIT);
                glTransDetails.setLocalAmount(glTransDetails.getLocalAmount().negate());
                glTransDetails.setTransactionAmount(glTransDetails.getTransactionAmount().negate());
            } else if (glTransDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                glTransDetails.setRecordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT);
            }

        } else if (postingType.equals(Constants.TRANSACTION_POSTING_TYPE.negative.v())) { // ghi am
            //RecordType 1 -> - || RecordType 2 -> +
            if (glTransDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                if (glTransDetails.getLocalAmount() != null && glTransDetails.getLocalAmount().compareTo(BigDecimal.ZERO) > 0)
                    glTransDetails.setLocalAmount(glTransDetails.getLocalAmount().negate());
                if (glTransDetails.getTransactionAmount() != null && glTransDetails.getTransactionAmount().compareTo(BigDecimal.ZERO) > 0)
                    glTransDetails.setTransactionAmount(glTransDetails.getTransactionAmount().negate());
            }

        }

        glTransDetails.setId(SnowflakeId.getInstance().nextId());
        glTransDetails.setCompanyId(cid);
        glTransDetails.setCreateBy(uid);
        glTransDetails.setUpdateBy(uid);
        glTransDetails.setStatus(Constants.ENTITY_ACTIVE);
        if (glTransHeader.getModuleId().equals(Constants.MODULE_ID.GL.v())) {
            glTransDetails.setReferenceItemId(glTransDetails.getId());
        } else {
            if (item.getReferenceItemId() == null) {
                throw new BusinessException(Constants.ValidationCode.edit_from_id_is_null);
            } else {
                glTransDetails.setReferenceItemId(item.getReferenceItemId());
            }
        }
        return glTransDetails;
    }

    private boolean hasSegment(ApTransDetailDTO item) {
        return item.getSegments() != null && !item.getSegments().isEmpty();
    }

    private boolean hasSegment(ArTransDetailsDTO item) {
        return item.getSegments() != null && !item.getSegments().isEmpty();
    }

    private boolean hasSegment(GlTransDetailsDTO item) {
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

    private void syncFiscalYearId(ArTransHeader arTransHeader, Map<Long, Long> periodFiscalYearMap) {
        if (arTransHeader.getPeriodId() == null) {
            return;
        }
        Long fiscalYearId = periodFiscalYearMap.get(arTransHeader.getPeriodId());
        if (fiscalYearId != null) {
            arTransHeader.setFiscalYearId(fiscalYearId);
        }
    }

    private void syncFiscalYearId(GlTransHeader glTransHeader, Map<Long, Long> periodFiscalYearMap) {
        if (glTransHeader.getPeriodId() == null) {
            return;
        }
        Long fiscalYearId = periodFiscalYearMap.get(glTransHeader.getPeriodId());
        if (fiscalYearId != null) {
            glTransHeader.setFiscalYearId(fiscalYearId);
        }
    }

    public String generateCode(Long cid, String uid, Instant date) {
        return supportService.generateCode(
                cid, uid,
                ConstantsAccounting.EntityType.gl_trans_header,
                null, date
        );
    }

    private TreasuryHeader createHeaderByImport(Long cid, String uid, TreasuryHeaderDTO headerDTO) {
        if (headerDTO.getPostingType() == null) {
            // Chứng từ bình thường -> lưu rõ postingType = common (1), không để null
            headerDTO.setPostingType(Constants.TRANSACTION_POSTING_TYPE.common.v());
        }

        TreasuryHeader rootHeader = resolveRootHeaderForCancel(cid, headerDTO);
        if (rootHeader != null) {
            headerDTO.setCancelStatus(Constants.CANCEL_STATUS_OPEN);
            headerDTO.setRootDocumentNumber(rootHeader.getDocumentNumber());
            headerDTO.setCancelFromId(rootHeader.getId());
        }

        TreasuryHeader header = TreasuryHeader.of(cid, uid, headerDTO);
        header.setType("TREASURY_HEADER");
        header.setTransactionStage(Constants.WORKFLOW_STATUS.draft.v());
        header.setStatus(Constants.ENTITY_ACTIVE);
        header.setDocumentNumber(generateCode(cid, uid, header.getPostingDate()));
        header.setFiscalYearId(getFiscalYearId(cid, uid, header.getPeriodId()));
        header.setId((SnowflakeId.getInstance().nextId()));
        updateTotalAmount(header, headerDTO);
        return header;
    }

    private TreasuryHeader resolveRootHeaderForCancel(Long cid, TreasuryHeaderDTO headerDTO) {
        if (headerDTO.getCancelFromId() == null) {
            return null;
        }
        // Chặn tạo chứng từ hủy thứ 2 cho cùng 1 chứng từ gốc (nếu chứng từ hủy trước đó chưa bị từ
        // chối) - xem checkCancel(). Nên gọi trước khi tạo (không chỉ để FE tự pre-check như GL/FA) để
        // tránh race khi FE không gọi /check-cancel trước.
        checkCancel(cid, headerDTO.getCancelFromId());
        return treasuryHeaderRepo.findByCompanyIdAndId(cid, headerDTO.getCancelFromId()).orElse(null);
    }

    public String checkCancel(Long cid, Long id) {
        TreasuryHeader canceled = treasuryHeaderRepo.getByCancelFromIdAndTransactionStage(
                cid, Constants.ENTITY_ACTIVE, id, Constants.TRANSACTION_HEADER_STATUS.reject.v());
        if (canceled != null) {
            throw new BusinessException(Constants.ValidationCode.cancellation_record_already_exists);
        }
        return "success";
    }

    private Long getFiscalYearId(Long cid, String uid, Long periodId) {
        PeriodDTO periodDTO = erpMdModuleService.getPeriod(cid, uid, periodId);
        if (periodDTO == null) {
            throw new BusinessException(errorMessage("period-not-found-with-id", periodId));
        }
        return periodDTO.getFiscalYearId();
    }

    private void updateTotalAmount(TreasuryHeader header, TreasuryHeaderDTO headerDTO){
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (TreasuryTransactionDTO transactionDTO : headerDTO.getTreasuryTransactionDTOS()) {
            totalAmount = totalAmount.add(transactionDTO.getPayAmount());
        }
        header.setTotalAmount(totalAmount);
    }

    private void applyPostingType(List<TreasuryDetailsDTO> dtos, Integer postingType) {
        if (dtos == null || dtos.isEmpty()) {
            return;
        }
        for (TreasuryDetailsDTO dto : dtos) {
            if (postingType == null || postingType.equals(Constants.TRANSACTION_POSTING_TYPE.common.v())) {
                if (Constants.TRANSACTION_RECORD_TYPE_CREDIT.equals(dto.getRecordType())) {
                    negateAmounts(dto);
                }
            } else if (postingType.equals(Constants.TRANSACTION_POSTING_TYPE.invert.v())) { //ghi dao
                if (Constants.TRANSACTION_RECORD_TYPE_DEBIT.equals(dto.getRecordType())) {
                    dto.setRecordType(Constants.TRANSACTION_RECORD_TYPE_CREDIT);
                    negateAmounts(dto);
                } else if (Constants.TRANSACTION_RECORD_TYPE_CREDIT.equals(dto.getRecordType())) {
                    dto.setRecordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT);
                }
            } else if (postingType.equals(Constants.TRANSACTION_POSTING_TYPE.negative.v())) { // ghi am
                if (Constants.TRANSACTION_RECORD_TYPE_DEBIT.equals(dto.getRecordType())) {
                    negateAmounts(dto);
                }
            }
        }
    }

    private void negateAmounts(TreasuryDetailsDTO dto) {
        if (dto.getLocalAmount() != null) {
            dto.setLocalAmount(dto.getLocalAmount().negate());
        }
        if (dto.getBaseAmount() != null) {
            dto.setBaseAmount(dto.getBaseAmount().negate());
        }
        if (dto.getTransactionAmount() != null) {
            dto.setTransactionAmount(dto.getTransactionAmount().negate());
        }
    }

    public List<TreasuryDetails> createDetailsByImport(Long cid, String uid, TreasuryHeader header, TreasuryHeaderDTO dto) {
        List<TreasuryDetails> detailsListSave = new ArrayList<>();
        List<TreasuryDetailsDTO> detailsDTOs = dto.getTreasuryDetails();
        detailsDTOs. forEach(detailsDTO -> {
            TreasuryDetails treasuryDetails = TreasuryDetails.of(cid, uid, detailsDTO);
            treasuryDetails.setTransactionAmount(detailsDTO.getTransactionAmount());
            treasuryDetails.setTreasuryHeaderId(header.getId());
            treasuryDetails.setVendorId(detailsDTO.getVendorId() != null ? detailsDTO.getVendorId() : header.getVendorId());
            treasuryDetails.setId((SnowflakeId.getInstance().nextId()));
            detailsListSave.add(treasuryDetails);
        });
        return detailsListSave;
    }

    public void processSegments(
            Long cid,
            String uid,
            List<TreasuryDetailsDTO> detailDTOs,
            List<TreasuryDetails> detailsSaved
    ) {
        for (int i = 0; i < detailDTOs.size(); i++) {

            TreasuryDetailsDTO item = detailDTOs.get(i);
            TreasuryDetails detail = detailsSaved.get(i);

            if (detail.getId() == null || item.getLocalAmount() == null || !hasSegment(item)) {
                continue;
            }

            CoElementDTO coElementDTO = CoElement.toDTOFromTreasuryTransactionDetailsDTO(cid, uid, item);

            CoElement coElement = CoElement.of(cid, uid, coElementDTO);

            coElement.setCompanyId(cid);
            coElement.setCreateBy(uid);
            coElement.setUpdateBy(uid);
            coElement.setStatus(Constants.ENTITY_ACTIVE);
            coElement.setTransactionItemId(detail.getId());

            coElement = coElementRepo.save(coElement);

            for (GlTransDetailsSegmentDTO segment : item.getSegments()) {
                createCoElementDetail(
                        cid,
                        uid,
                        segment,
                        coElement
                );
            }
        }
    }

    public void createCoElementDetail(Long cid, String uid, GlTransDetailsSegmentDTO segment, CoElement coElement) {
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
        coElementDetailRepo.save(coElementDetail);
    }

    private boolean hasSegment(TreasuryDetailsDTO item) {
        return item.getSegments() != null && !item.getSegments().isEmpty();
    }

    public void createTreasuryHistories(
            Long cid,
            String uid,
            List<TreasuryTransactionDTO> dtos,
            Long treasuryProfileId,
            Long treasuryHeaderId,
            Long referenceId,
            Integer transDocType) {

        TreasuryProfile profile = getActiveProfile(treasuryProfileId, cid);
        List<Long> transactionIds = getTransactionIds(dtos);
        List<TreasuryTransaction> transactions = getTransactions(transactionIds, cid);
        //Map<Long, TreasuryTransaction> transactionMap = toTransactionMap(transactions);
        Set<Long> forecastIds = getForecastIds(transactions);

        validatePaymentOrder(treasuryProfileId, forecastIds);

        List<TransactionPaymentHistory> histories = createHistories(
                cid,
                uid,
                dtos,
                //transactionMap,
                profile,
                treasuryHeaderId,
                referenceId,
                transDocType);

        transactionPaymentHistoryRepo.saveAll(histories);

    }

    private TreasuryProfile getActiveProfile(Long treasuryProfileId, Long cid) {
        return treasuryProfileRepo.findByIdAndCompanyIdAndStatus(treasuryProfileId, cid, Constants.ENTITY_ACTIVE)
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.treasury_profile_obj_not_found));
    }

    private List<Long> getTransactionIds(List<TreasuryTransactionDTO> dtos) {
        return dtos.stream()
                .map(TreasuryTransactionDTO::getId)
                .toList();
    }

    private List<TreasuryTransaction> getTransactions(List<Long> transactionIds, Long cid) {
        return transactionRepo.findByIdInAndCompanyId(transactionIds, cid).orElse(Collections.emptyList());
    }

    private Set<Long> getForecastIds(List<TreasuryTransaction> transactions) {
        return transactions.stream()
                .map(TreasuryTransaction::getForecastId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
    }

    private void validatePaymentOrder(Long treasuryProfileId, Set<Long> selectedForecastIds) {
        List<TreasuryForecast> forecasts = forecastRepo.findByTreasuryProfileIdOrderByPaymentDateAsc(
                        treasuryProfileId);

        for (TreasuryForecast forecast : forecasts) {
            if ("PAID".equals(forecast.getState())) {
                continue;
            }

            if (!selectedForecastIds.contains(forecast.getId())) {
                // Gặp kỳ unpaid đầu tiên không được chọn
                // => tất cả kỳ phía sau cũng không được chọn
                boolean hasLaterSelected = forecasts.stream()
                        .filter(f -> f.getPaymentDate().isAfter(forecast.getPaymentDate()))
                        .anyMatch(f -> selectedForecastIds.contains(f.getId()));

                if (hasLaterSelected) {
                    throw new BusinessException(errorMessage("pay-installment-first", forecast.getInstallmentNo()));
                }

                break;
            }
        }
    }

    private List<TransactionPaymentHistory> createHistories(
            Long cid,
            String uid,
            List<TreasuryTransactionDTO> dtos,
            TreasuryProfile profile,
            Long treasuryHeaderId,
            Long referenceId,
            Integer transDocType) {

        List<TransactionPaymentHistory> histories = new ArrayList<>();

        for (TreasuryTransactionDTO dto : dtos) {

            BigDecimal amount = referenceId == null ? dto.getPayAmount() : dto.getPayAmount().negate();

            histories.add(TransactionPaymentHistory.of(
                    cid,
                    uid,
                    profile.getId(),
                    profile.getContractId(),
                    dto.getId(),
                    treasuryHeaderId,
                    amount,
                    transDocType,
                    referenceId,
                    "DRAFT"));
        }

        return histories;
    }
}
