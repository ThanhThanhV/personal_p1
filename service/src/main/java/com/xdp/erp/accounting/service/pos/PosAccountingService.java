package com.xdp.erp.accounting.service.pos;

import com.xdp.erp.accounting.dto.pos.DoHeaderDTO;
import com.xdp.erp.accounting.dto.pos.DoPaymentDTO;
import com.xdp.erp.accounting.dto.pos.PosEventConstants;
import com.xdp.erp.accounting.dto.pos.PosEventMessage;
import com.xdp.erp.accounting.model.ArTransHeader;
import com.xdp.erp.accounting.repo.ArTransHeaderRepo;
import com.xdp.erp.accounting.service.ArTransHeaderService;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.share.dto.ArTransDetailShareDto;
import com.xdp.erp.accounting.share.dto.ArTransHeaderShareDto;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.erp.AccountRefDTO;
import com.xdp.md.sdk.dto.erp.PeriodDTO;
import com.xdp.md.sdk.dto.erp.TransCoaDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class PosAccountingService {

    private final ArTransHeaderService arTransHeaderService;
    private final ArTransHeaderRepo arTransHeaderRepo;
    private final ErpMdModuleService erpMdModuleService;

    @Transactional
    public Object processCreate(PosEventMessage message) {
        Long cid = message.getCompanyId();
        String uid = message.getUserId();
        DoHeaderDTO doHeader = message.getPayload();

        log.info("---> PosAccountingService.processCreate() ---> START traceId={}, billId={}, cid={}",
                message.getTraceId(), doHeader.getBillId(), cid);

        try {
            // 1. Check duplicate
            List<ArTransHeader> existing = arTransHeaderRepo.findByCompanyIdAndDeliveryOrderIds(cid, doHeader.getBillId());
            if (!existing.isEmpty()) {
                log.warn("---> PosAccountingService.processCreate() ---> DUPLICATE billId={}, skip", doHeader.getBillId());
                return null;
            }

//            Map<Long,ErpAccountDTO> erpAccountDTOS = erpMdModuleService.getAllAccountByCid(cid,uid);

            // 2. Validate
            validatePosData(doHeader);

            // 3. Lấy master data
            List<TransCoaDTO> transCoaDTOS = erpMdModuleService.getTransCoaByCode(cid, uid, PosEventConstants.TRANSACTION_CODE);
            if (ObjectUtils.isEmpty(transCoaDTOS)) {
                throw new BusinessException("Not found transCodes by code: " + PosEventConstants.TRANSACTION_CODE);
            }
            PeriodDTO periodDTO = erpMdModuleService.getPeriodByDate(cid, uid, doHeader.getDeliDate().toInstant());

            // 4. Mỗi DoPayment tạo 1 ArTransHeaderShareDto riêng
            List<ArTransHeaderShareDto> dtos = new ArrayList<>();

            for (DoPaymentDTO doPayment : doHeader.getPayment()) {
                // Tìm phần tử khớp với phương thức thanh toán
                TransCoaDTO transCoaDTO = transCoaDTOS.stream()
                        .filter(x -> x.getPaymentMethodCode() != null && x.getPaymentMethodCode().equals(doPayment.getPaymentMethod()))
                        .findFirst()
                        // Nếu không tìm thấy, lấy ngay phần tử đầu tiên của danh sách (vì danh sách chắc chắn không rỗng)
                        .orElse(transCoaDTOS.get(0));

                if (ObjectUtils.isEmpty(transCoaDTO.getItems())) {
                    throw new BusinessException("Chưa cấu tài khoản cho loại giao dịch: " + PosEventConstants.TRANSACTION_CODE);
                }
                AccountRefDTO accountDebit = transCoaDTO.getItems()
                        .stream().filter(x -> PosEventConstants.DEBIT_1.equals(x.getAccountRefType()))
                        .findFirst().orElse(null);
                AccountRefDTO accountCredit = transCoaDTO.getItems()
                        .stream().filter(x -> PosEventConstants.CREDIT_2.equals(x.getAccountRefType()))
                        .findFirst().orElse(null);
                if (accountDebit == null || accountDebit.getRefAccountId() == null) {
                    throw new BusinessException("Tài khoản bên nợ cho loại giao dịch: " + PosEventConstants.TRANSACTION_CODE);
                }
                if (accountCredit == null || accountCredit.getRefAccountId() == null) {
                    throw new BusinessException("Tài khoản bên có cho loại giao dịch: " + PosEventConstants.TRANSACTION_CODE);
                }

                // logic cũ v1 tạm để đây
                //  Lookup PaymentMethodDTO từ doPayment.getPaymentMethod()
                // PaymentMethodDTO pm = paymentMethodMap.get(doPayment.getPaymentMethod());
                // if (pm == null || pm.getPaymentType() == null || pm.getPaymentType() != 2) continue;
//                if (pm.getCashAccountId() == null || pm.getArAccountId() == null) {
//                    throw new BusinessException("Thiếu cấu hình TK tiền/công nợ cho phương thức: " + pm.getPaymentCode());
//                }
                // Xác định hình thức thanh toán (Tiền mặt/Ngân hàng)
                // Integer payMethodType = 2; // Mặc định ngân hàng
                // AccountDTO acc = accountMap.get(pm.getCashAccountId());
                // if (acc != null && acc.getAccountCode() != null && acc.getAccountCode().startsWith("111")) {
                //     payMethodType = 1; // Tiền mặt
                // }

                ArTransHeaderShareDto paymentHeader = new ArTransHeaderShareDto();
                paymentHeader.setCustomerId(doHeader.getCustomerId());
                paymentHeader.setDescription("Thu tiền bán hàng: " + doHeader.getDoName());
                paymentHeader.setDocDate(doHeader.getDeliDate().toInstant());
                paymentHeader.setModuleId(2L); // AR
                paymentHeader.setPostingType(1);
                paymentHeader.setTransStage(1);
                paymentHeader.setStatus(1);
                paymentHeader.setIsClearing(false);
                paymentHeader.setExchangeRate(BigDecimal.ONE);
                paymentHeader.setFiscalYearId(periodDTO.getFiscalYearId());
                paymentHeader.setCancelStatus(0);
                paymentHeader.setPeriodId(periodDTO.getId());
                paymentHeader.setTransactionTypeId(transCoaDTO.getTransactionTypeId());
                paymentHeader.setSobId(transCoaDTO.getSetOfBooksId());
                paymentHeader.setArDocType(Constants.AR_DOC_TYPE.incomingPayment.v());
                paymentHeader.setTaxCal(1);
                paymentHeader.setReferenceDocument(doHeader.getBillId());
                paymentHeader.setDeliveryOrderIds(doHeader.getBillId());
                paymentHeader.setRootDocumentNumber(null);
                paymentHeader.setPaymentMethod(doPayment.getPaymentMethodId());
                paymentHeader.setFromCurrencyId(doHeader.getCurrencyId());
                paymentHeader.setInvoiceSign(doHeader.getInvoiceSerial());
                paymentHeader.setInvoiceFormat(doHeader.getInvoiceFormat());
                paymentHeader.setInvoiceNumber(doHeader.getInvoiceNo());
                paymentHeader.setPostingDate(doHeader.getDeliDate().toInstant());
                paymentHeader.setCompanyId(cid);
                paymentHeader.setCreateBy(uid);

                // === 2 dòng detail: Nợ TK Tiền + Có TK Công nợ ===
                List<ArTransDetailShareDto> details = new ArrayList<>();
                BigDecimal amount = Optional.ofNullable(doPayment.getPaymentAmt()).orElse(BigDecimal.ZERO);

                // Nợ TK Tiền
                ArTransDetailShareDto d1 = new ArTransDetailShareDto();
                d1.setAccountId(accountDebit.getRefAccountId());
                d1.setRecordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT);
                d1.setLocalAmount(amount);
                d1.setBaseAmount(amount);
                d1.setCustomerId(doHeader.getCustomerId());
                d1.setDeliveryOrderId(doHeader.getId());
                d1.setClearingStatus(1);
                d1.setBlockStatus(1);
                d1.setDescription("Chi tiết tài khoản nợ TK Tiền ");
                d1.setIndexItem(1);
                details.add(d1);

                // Có TK Công nợ
                ArTransDetailShareDto d2 = new ArTransDetailShareDto();
                d2.setAccountId(accountCredit.getRefAccountId());
                d2.setRecordType(Constants.TRANSACTION_RECORD_TYPE_CREDIT);
                d2.setLocalAmount(amount.negate());
                d2.setBaseAmount(amount.negate());
                d2.setCustomerId(doHeader.getCustomerId());
                d2.setDeliveryOrderId(doHeader.getId());
                d2.setClearingStatus(1);
                d2.setBlockStatus(1);
                d1.setDescription("Chi tiết tài khoản công nợ");
                d2.setIndexItem(2);
                details.add(d2);

                paymentHeader.setDetails(details);
                dtos.add(paymentHeader);
            }
            // 5. Gọi createByDo cho từng payment header
            List<ArTransHeaderShareDto> results = new ArrayList<>();
            for (ArTransHeaderShareDto dto : dtos) {
                ArTransHeaderShareDto result = arTransHeaderService.createByDo(cid, uid, dto);
                results.add(result);
            }

            log.info("---> PosAccountingService.processCreate() ---> SUCCESS traceId={}, billId={}, count={}",
                    message.getTraceId(), doHeader.getBillId(), results.size());

            // TODO: Callback update paymentStatus = SUCCESS on DoHeader

            return results;

        } catch (Exception e) {
            log.error("---> PosAccountingService.processCreate() ---> ERROR traceId={}, billId={}: {}",
                    message.getTraceId(), doHeader.getBillId(), e.getMessage(), e);
            // TODO: Callback update paymentStatus = ERROR on DoHeader
            throw e;
        }
    }

    @Transactional
    public void processCancel(PosEventMessage message) {
        Long cid = message.getCompanyId();
        String uid = message.getUserId();
        DoHeaderDTO doHeader = message.getPayload();

        log.info("---> PosAccountingService.processCancel() ---> START traceId={}, billId={}, cid={}",
                message.getTraceId(), doHeader.getBillId(), cid);

        try {
            // Revert tất cả ArTransHeader theo deliveryOrderIds (doId)
            arTransHeaderService.processRevertByDo(cid, uid, doHeader.getId().toString());

            log.info("---> PosAccountingService.processCancel() ---> SUCCESS traceId={}, billId={}",
                    message.getTraceId(), doHeader.getBillId());

            // TODO: Callback update paymentStatus = CANCELLED on DoHeader

        } catch (Exception e) {
            log.error("---> PosAccountingService.processCancel() ---> ERROR traceId={}, billId={}: {}",
                    message.getTraceId(), doHeader.getBillId(), e.getMessage(), e);
            throw e;
        }
    }

    // ===================== Validation =====================

    private void validatePosData(DoHeaderDTO doHeader) {
        if (doHeader.getCustomerId() == null) {
            throw new BusinessException("Mã khách hàng không được để trống");
        }
        if (doHeader.getDeliDate() == null) {
            throw new BusinessException("Ngày hạch toán không được để trống");
        }
        if (ObjectUtils.isEmpty(doHeader.getPayment())) {
            throw new BusinessException("Danh sách thanh toán không được để trống");
        }
    }
}
