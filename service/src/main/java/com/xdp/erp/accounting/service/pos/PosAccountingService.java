package com.xdp.erp.accounting.service.pos;

import com.xdp.erp.accounting.dto.pos.PosEventConstants;
import com.xdp.erp.accounting.model.ArTransHeader;
import com.xdp.erp.accounting.model.Invoice;
import com.xdp.erp.accounting.repo.ArTransHeaderRepo;
import com.xdp.erp.accounting.repo.InvoiceRepo;
import com.xdp.erp.accounting.request.oldMd.ApproveRequest;
import com.xdp.erp.accounting.service.ArTransHeaderService;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.share.dto.ArTransDetailShareDto;
import com.xdp.erp.accounting.share.dto.ArTransHeaderShareDto;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.erp.AccountRefDTO;
import com.xdp.md.sdk.dto.erp.PeriodDTO;
import com.xdp.md.sdk.dto.erp.TransCoaDTO;
import com.xdp.scm_inv.sdk.dto.pos.DoHeaderDTO;
import com.xdp.scm_inv.sdk.dto.pos.DoPaymentDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.ParseException;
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
    private final InvoiceRepo invoiceRepo;

    @Transactional
    public Object processCreate(Long cid, String uid, DoHeaderDTO doHeader) {
        log.info("---> PosAccountingService.processCreate() ---> START billId={}, cid={}", doHeader.getBillId(), cid);

        try {
            // 1. Check duplicate
            List<ArTransHeader> existing = arTransHeaderRepo.findByCompanyIdAndDeliveryOrderIds(cid, doHeader.getBillId());
            if (!existing.isEmpty()) {
                log.warn("---> PosAccountingService.processCreate() ---> DUPLICATE billId={}, skip", doHeader.getBillId());
                return null;
            }

            // 2. Validate
            validatePosData(doHeader);

            // 3. Lấy master data
            List<TransCoaDTO> transCoaDTOS = erpMdModuleService.getTransCoaByCode(cid, uid, PosEventConstants.TRANSACTION_CODE);
            if (ObjectUtils.isEmpty(transCoaDTOS)) {
                throw new BusinessException("Không tìm thấy loại giao dịch: " + PosEventConstants.TRANSACTION_CODE);
            }
            PeriodDTO periodDTO = erpMdModuleService.getPeriodByDate(cid, uid, doHeader.getDeliDate().toInstant());
            if (periodDTO == null) {
                throw new BusinessException("Không tìm thấy kỳ thanh toán: " + doHeader.getDeliDate().toString());
            }

            // 4. Mỗi DoPayment tạo 1 ArTransHeaderShareDto riêng
            List<ArTransHeaderShareDto> dtos = new ArrayList<>();
            StringBuilder errors = new StringBuilder();

            for (DoPaymentDTO doPayment : doHeader.getPayment()) {
                TransCoaDTO transCoaDTO = transCoaDTOS.stream()
                        .filter(x -> x.getPaymentMethodCode() != null && x.getPaymentMethodCode().equals(doPayment.getPaymentMethod()))
                        .findFirst()
                        .orElse(null);
                if (transCoaDTO == null) {
                    errors.append("Không tìm thấy hình thức thanh toán: ")
                            .append(doPayment.getPaymentMethod())
                            .append(" của loại giao dịch: ")
                            .append(PosEventConstants.TRANSACTION_CODE).append("; ");
                    continue;
                }

                if (ObjectUtils.isEmpty(transCoaDTO.getItems())) {
                    errors.append("Chưa cấu hình tài khoản cho hình thức thanh toán: ")
                            .append(doPayment.getPaymentMethod())
                            .append(" của loại giao dịch: ")
                            .append(PosEventConstants.TRANSACTION_CODE).append("; ");
                    continue;
                }

                AccountRefDTO accountDebit = transCoaDTO.getItems()
                        .stream().filter(x -> PosEventConstants.DEBIT_1.equals(x.getAccountRefType()))
                        .findFirst().orElse(null);
                AccountRefDTO accountCredit = transCoaDTO.getItems()
                        .stream().filter(x -> PosEventConstants.CREDIT_2.equals(x.getAccountRefType()))
                        .findFirst().orElse(null);
                if (accountDebit == null || accountDebit.getRefAccountId() == null) {
                    errors.append("Không được để trống tài khoản bên nợ của hình thức thanh toán: ").append(doPayment.getPaymentMethod()).append("; ");
                    continue;
                }
                if (accountCredit == null || accountCredit.getRefAccountId() == null) {
                    errors.append("Không được để trống tài khoản bên có của hình thức thanh toán: ").append(doPayment.getPaymentMethod()).append("; ");
                    continue;
                }

                ArTransHeaderShareDto paymentHeader = new ArTransHeaderShareDto();
                paymentHeader.setCustomerId(doHeader.getCustomerId());
                paymentHeader.setDescription("Thu tiền bán hàng billId: " + doHeader.getDoName() + "; phương thức thanh toán: " + doPayment.getPaymentMethod());
                paymentHeader.setDocDate(doHeader.getDeliDate().toInstant());
                paymentHeader.setModuleId(2L);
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
                paymentHeader.setBillId(doHeader.getBillId());
                paymentHeader.setRootDocumentNumber(null);
                paymentHeader.setPaymentMethod(doPayment.getPaymentMethodId());
                paymentHeader.setFromCurrencyId(doHeader.getCurrencyId());
                paymentHeader.setInvoiceSign(doHeader.getInvoiceSerial());
                paymentHeader.setInvoiceFormat(doHeader.getInvoiceFormat());
                paymentHeader.setInvoiceNumber(doHeader.getInvoiceNo());
                paymentHeader.setPostingDate(doHeader.getDeliDate().toInstant());
                paymentHeader.setCompanyId(cid);
                paymentHeader.setCreateBy(uid);

                List<ArTransDetailShareDto> details = new ArrayList<>();
                BigDecimal amount = Optional.ofNullable(doPayment.getPaymentAmt()).orElse(BigDecimal.ZERO);

                ArTransDetailShareDto d1 = new ArTransDetailShareDto();
                d1.setAccountId(accountDebit.getRefAccountId());
                d1.setRecordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT);
                d1.setLocalAmount(amount);
                d1.setBaseAmount(amount);
                d1.setCustomerId(doHeader.getCustomerId());
                d1.setDeliveryOrderId(doHeader.getId());
                d1.setClearingStatus(1);
                d1.setBlockStatus(1);
                d1.setDescription("Chi tiết tài khoản nợ TK Tiền");
                d1.setIndexItem(1);
                details.add(d1);

                ArTransDetailShareDto d2 = new ArTransDetailShareDto();
                d2.setAccountId(accountCredit.getRefAccountId());
                d2.setRecordType(Constants.TRANSACTION_RECORD_TYPE_CREDIT);
                d2.setLocalAmount(amount.negate());
                d2.setBaseAmount(amount.negate());
                d2.setCustomerId(doHeader.getCustomerId());
                d2.setDeliveryOrderId(doHeader.getId());
                d2.setClearingStatus(1);
                d2.setBlockStatus(1);
                d2.setDescription("Chi tiết tài khoản công nợ");
                d2.setIndexItem(2);
                details.add(d2);

                paymentHeader.setDetails(details);
                dtos.add(paymentHeader);
            }

            if (errors.length() > 0) throw new BusinessException(errors.toString());

            // 5. Tạo và approve từng AR header để GL được sinh
            List<ArTransHeaderShareDto> results = new ArrayList<>();
            for (ArTransHeaderShareDto dto : dtos) {
                ArTransHeaderShareDto result = arTransHeaderService.createByDo(cid, uid, dto);
                results.add(result);
                try {
                    arTransHeaderService.changeStage(cid, uid, new ApproveRequest(result.getId(), Constants.TRANSACTION_HEADER_STATUS.approved.v()));
                } catch (ParseException e) {
                    log.error("---> PosAccountingService.processCreate() ---> changeStage FAILED headerId={}: {}", result.getId(), e.getMessage(), e);
                    throw new BusinessException("Lỗi approve AR Trans: " + e.getMessage());
                }
            }

            log.info("---> PosAccountingService.processCreate() ---> SUCCESS billId={}, count={}", doHeader.getBillId(), results.size());
            return results;

        } catch (Exception e) {
            log.error("---> PosAccountingService.processCreate() ---> ERROR billId={}: {}", doHeader.getBillId(), e.getMessage(), e);
            throw e;
        }
    }

    @Transactional
    public void processCancel(Long cid, String uid, DoHeaderDTO doHeader) {
        log.info("---> PosAccountingService.processCancel() ---> START billId={}, cid={}", doHeader.getBillId(), cid);
        try {
            arTransHeaderService.processRevertByDo(cid, uid, doHeader.getId().toString());
            log.info("---> PosAccountingService.processCancel() ---> SUCCESS, billId={}", doHeader.getBillId());
        } catch (Exception e) {
            log.error("---> PosAccountingService.processCancel() ---> ERROR billId={}: {}", doHeader.getBillId(), e.getMessage(), e);
            throw e;
        }
    }

    @Transactional
    public void processSyncInvoice(Long cid, String uid, DoHeaderDTO doHeader) {
        log.info("---> PosAccountingService.processSyncInvoice() ---> START billId={}, cid={}", doHeader.getBillId(), cid);

        List<ArTransHeader> headers = arTransHeaderRepo.findAllByCompanyIdAndBillId(cid, doHeader.getBillId());
        if (headers.isEmpty()) {
            log.warn("---> PosAccountingService.processSyncInvoice() ---> NOT FOUND ArTransHeader for billId={}, skip", doHeader.getBillId());
            return;
        }

        for (ArTransHeader header : headers) {
            Invoice invoice = invoiceRepo.findByCompanyIdAndTransHeaderIdAndStatus(cid, header.getId(), 1)
                    .orElse(null);

            if (invoice == null) {
                invoice = new Invoice();
                invoice.setCompanyId(cid);
                invoice.setTransHeaderId(header.getId());
                invoice.setCreateBy(uid);
                invoice.setStatus(1);
            } else {
                invoice.setUpdateBy(uid);
            }

            invoice.setInvoiceNumber(doHeader.getInvoiceNo());
            invoice.setInvoiceDate(doHeader.getInvoiceDate() != null ? doHeader.getInvoiceDate().toInstant() : null);
            invoice.setInvoiceSign(doHeader.getInvoiceSerial());
            invoice.setInvoiceFormat(doHeader.getInvoiceFormat());

            invoiceRepo.save(invoice);
        }

        log.info("---> PosAccountingService.processSyncInvoice() ---> SUCCESS billId={}, invoiceNo={}",
                doHeader.getBillId(), doHeader.getInvoiceNo());
    }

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
