package com.xdp.erp.accounting.utils;

import com.xdp.erp.accounting.dto.CustomerDTO;
import com.xdp.erp.accounting.service.ErpMdModuleService;

import com.xdp.md.sdk.dto.UnitDTO;import com.xdp.md.sdk.dto.erp.*;
import com.xdp.erp.accounting.share.dto.VendorDTO;
import org.springframework.stereotype.Component;

import java.util.*; 
import java.time.*;
import java.util.*;
import java.util.function.Function;

@Component
public class CommonDataUtils {

    private static ErpMdModuleService erpMdModuleService;

    public CommonDataUtils(ErpMdModuleService erpMdModuleService) {
        CommonDataUtils.erpMdModuleService = erpMdModuleService;
    }

    public static Map<Long, TransactionTypeDTO> getTransactionTypeDTOByMap(Long cid, String uid) {
        List<TransactionTypeDTO> transactionTypeDTOs = erpMdModuleService.getTransactionTypeDTOs(cid, uid);
        return CommonUtils.collectToMap(
                transactionTypeDTOs,
                TransactionTypeDTO::getId,
                Function.identity(),
                Comparator.comparing(TransactionTypeDTO::getCreateDate).reversed()
        );
    }

    public static Map<Long, UnitDTO> getCurrencyDTOByMap(Long cid, String uid) {
        List<UnitDTO> currencyDTOs = erpMdModuleService.getAllUnitCurrencyByCid(cid, uid);
        return CommonUtils.collectToMap(
                currencyDTOs,
                UnitDTO::getId,
                Function.identity(),
                Comparator.comparing(UnitDTO::getCreateDate).reversed()
        );
    }

    public static Optional<UnitDTO> getCurrencyByCode(Long cid, String uid, String currencyCode) {
        List<UnitDTO> currencyDTOs =
                erpMdModuleService.getAllUnitCurrencyByCid(cid, uid);

        return currencyDTOs.stream()
                .filter(c -> currencyCode.equals(c.getCode()))
                .filter(c -> c.getCreateDate() != null)
                .max(Comparator.comparing(UnitDTO::getCreateDate));
    }


    public static Map<Long, UnitDTO> getCurrencyDTOByMap(Long cid, String uid, Set<Long> ids) {
        List<UnitDTO> currencyDTOs = erpMdModuleService.getListUnitDTOByIds(cid, uid, List.copyOf(ids));
        return CommonUtils.collectToMap(
                currencyDTOs,
                UnitDTO::getId,
                Function.identity(),
                Comparator.comparing(UnitDTO::getCreateDate).reversed()
        );
    }

    public static Map<Long, PeriodDTO> getPeriodDTOByMap(Long cid, String uid) {
        List<PeriodDTO> periodDTOs = erpMdModuleService.getAllPeriodDTO(cid, uid);
        return CommonUtils.collectToMap(
                periodDTOs,
                PeriodDTO::getId,
                Function.identity(),
                Comparator.comparing(PeriodDTO::getCreateDate).reversed()
        );
    }

    public static Map<Long, DocumentTypeDTO> getDocumentTypeDTOByMap(Long cid, String uid) {
        List<DocumentTypeDTO> documentTypeDTOs = erpMdModuleService.getAllDocumentType(cid, uid);
        return CommonUtils.collectToMap(
                documentTypeDTOs,
                DocumentTypeDTO::getId,
                Function.identity(),
                Comparator.comparing(DocumentTypeDTO::getCreateDate).reversed()
        );
    }

    public static Map<Long, FiscalYearDTO> getFiscalYearDTOByMap(Long cid, String uid, Set<Long> ids) {
        List<FiscalYearDTO> fiscalYearDTOs = erpMdModuleService.listFiscalYearByIds(cid, uid, List.copyOf(ids));
        return CommonUtils.collectToMap(
                fiscalYearDTOs,
                FiscalYearDTO::getId,
                Function.identity(),
                Comparator.comparing(FiscalYearDTO::getCreateDate).reversed()
        );
    }

    public static Map<String, DocumentTypeDTO> getDocumentTypeDTOByCodeMap(Long cid, String uid) {
        List<DocumentTypeDTO> documentTypeDTOs =
                erpMdModuleService.getAllDocumentType(cid, uid);

        return CommonUtils.collectToMap(
                documentTypeDTOs,
                DocumentTypeDTO::getTypeCode,
                Function.identity(),
                Comparator.comparing(DocumentTypeDTO::getCreateDate).reversed()
        );
    }

    public static DocumentTypeDTO getDocumentTypeByCodeFromMap(Long cid, String uid, String documentTypeCode) {
        return getDocumentTypeDTOByCodeMap(cid, uid).get(documentTypeCode);
    }

    public static Map<String, PaymentMethodDTO> getPaymentMethodDTOByCodeMap(Long cid, String uid) {
        List<PaymentMethodDTO> paymentMethodDTOS =
                erpMdModuleService.getAllPaymentMethod(cid, uid);

        return CommonUtils.collectToMap(
                paymentMethodDTOS,
                PaymentMethodDTO::getPaymentCode,
                Function.identity(),
                Comparator.comparing(PaymentMethodDTO::getCreateDate).reversed()
        );
    }

    public static PaymentMethodDTO getPaymentMethodByCodeFromMap(
            Long cid, String uid, String paymentMethodCode
    ) {
        return getPaymentMethodDTOByCodeMap(cid, uid).get(paymentMethodCode);
    }

    public static Map<String, ErpAccountDTO> getAccountDTOByCodeMap(Long cid, String uid) {
        List<ErpAccountDTO> accountDTOS =
                erpMdModuleService.getAllAccountByCid(cid, uid);

        return CommonUtils.collectToMap(
                accountDTOS,
                ErpAccountDTO::getAccountCode,
                Function.identity(),
                Comparator.comparing(ErpAccountDTO::getCreateDate).reversed()
        );
    }

    public static ErpAccountDTO getAccountByCodeFromMap(Long cid, String uid, String accountCode
    ) {
        return getAccountDTOByCodeMap(cid, uid).get(accountCode);
    }

    public static Map<Long, FiscalYearDTO> getFiscalYearDTOByMap(Long cid, String uid) {
        List<FiscalYearDTO> fiscalYearDTOs = erpMdModuleService.getFiscalYearDTOs(cid, uid);
        return CommonUtils.collectToMap(
                fiscalYearDTOs,
                FiscalYearDTO::getId,
                Function.identity(),
                Comparator.comparing(FiscalYearDTO::getCreateDate).reversed()
        );
    }

    public static Map<Long, ErpAccountDTO> getAccountDTOByMap(Long cid, String uid) {
        List<ErpAccountDTO> accountDTOs = erpMdModuleService.getAllAccountByCid(cid, uid);
        return CommonUtils.collectToMap(
                accountDTOs,
                ErpAccountDTO::getId,
                Function.identity(),
                Comparator.comparing(ErpAccountDTO::getCreateDate).reversed()
        );
    }

    public static Map<Long, AccountChartDTO> getAccountChartDTOByMap(Long cid, String uid) {
        List<AccountChartDTO> accountChartDTOs = erpMdModuleService.getAccountChartDTOs(cid, uid);
        return CommonUtils.collectToMap(
                accountChartDTOs,
                AccountChartDTO::getId,
                Function.identity(),
                Comparator.comparing(AccountChartDTO::getCreateDate).reversed()
        );
    }

    public static Map<Long, CustomerDTO> getCustomerDTOByMap(Long cid, String uid) {
        List<CustomerDTO> customerDTOs = erpMdModuleService.getAllCustomerByCid(cid, uid);
        return CommonUtils.collectToMap(
                customerDTOs,
                CustomerDTO::getId,
                Function.identity(),
                Comparator.comparing(
                        CustomerDTO::getCreateDate,
                        Comparator.nullsLast(Comparator.reverseOrder())
                )
        );
    }

    public static Map<Long, VendorDTO> getVendorDTOByMap(Long cid, String uid) {
        List<VendorDTO> vendorDTOs = erpMdModuleService.getAllVendorByCid(cid, uid);
        return CommonUtils.collectToMap(
                vendorDTOs,
                VendorDTO::getId,
                Function.identity(),
                Comparator.comparing(VendorDTO::getCreateDate).reversed()
        );
    }

    public static Map<Long, TermDTO> getTermDTOByMap(Long cid, String uid, String search) {
        List<TermDTO> termDTOs = erpMdModuleService.getTermDTOs(cid, uid);
        return CommonUtils.collectToMap(
                termDTOs,
                TermDTO::getId,
                Function.identity(),
                Comparator.comparing(TermDTO::getCreateDate).reversed()
        );
    }

    public static Map<Long, SetOfBookDTO> getSetOfBookDTOByMap(Long cid, String uid) {
        List<SetOfBookDTO> setOfBookDTOs = erpMdModuleService.getSetOfBookDTOs(cid, uid);
        return CommonUtils.collectToMap(
                setOfBookDTOs,
                SetOfBookDTO::getId,
                Function.identity(),
                Comparator.comparing(SetOfBookDTO::getCreateDate).reversed()
        );
    }

    public static Map<Long, TaxDTO> getTaxDTOs(Long cid, String uid, Set<Long> ids) {
        List<TaxDTO> taxDTOs = erpMdModuleService.getTaxDTOs(cid, uid, ids);
        return CommonUtils.collectToMap(
                taxDTOs,
                TaxDTO::getId,
                Function.identity(),
                Comparator.comparing(TaxDTO::getCreateDate).reversed()
        );
    }

    public static SetOfBookDTO getLatestSetOfBookRequired(Long cid, String uid) {
        return erpMdModuleService.getSetOfBookDTOs(cid, uid).stream()
                .filter(s -> Objects.equals(s.getSobCode(), "VAS"))
                .max(Comparator.comparing(SetOfBookDTO::getCreateDate))
                .orElseThrow(() -> new IllegalStateException("No SetOfBook found"));
    }

}
