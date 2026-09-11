package com.xdp.erp.accounting.service.print;

import com.xdp.erp.accounting.dto.*;
import com.xdp.erp.accounting.model.*;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.service.GlTransHeaderService;
import com.xdp.erp.accounting.share.dto.BankDTO;
import com.xdp.erp.accounting.share.dto.VendorDTO;
import com.xdp.erp.accounting.utils.CommonUtils;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.md.sdk.dto.UnitDTO;import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MapUtils;
import com.xdp.lib.utils.MapperUtils;
import com.xdp.md.sdk.dto.erp.CompanyCodeDTO;
import com.xdp.md.sdk.dto.erp.ErpAccountDTO;
import com.xdp.md.sdk.dto.erp.HouseBankDTO;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*; 
import java.time.*;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.xdp.erp.accounting.utils.ErrorUtil.errorMessage;


@Service
@RequiredArgsConstructor
@Transactional
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class TransHeaderPrintService {

    static final String TYPE_AR = "AR";
    static final String TYPE_AP = "AP";

    final GlTransHeaderRepo glTransHeaderRepo;
    final GlTransDetailsRepo glTransDetailsRepo;
    final ArTransHeaderRepo arTransHeaderRepo;
    final ArTransDetailsRepo arTransDetailsRepo;
    final ApTransHeaderRepo apTransHeaderRepo;
    final ApTransDetailsRepo apTransDetailsRepo;

    final OffsettingItemRepo offsettingItemRepo;
    final ErpMdModuleService erpMdModuleService;

    public PrintDebitAndCreditDTO printData(Long cid, String uid, Long id, String type) {
        PrintDebitAndCreditDTO printDataDTO;
        Long customerId;
        Long vendorId;
        Long currencyId;
        Set<Long> accountIds;
        String currencyName = StringUtils.EMPTY;
        String payerName = StringUtils.EMPTY;
        String payerAddress = StringUtils.EMPTY;

        if (type.equalsIgnoreCase(TYPE_AR)) {
            ArTransHeader arTransHeader = arTransHeaderRepo.findByCompanyIdAndId(cid, id).orElse(null);
            if (ObjectUtils.isEmpty(arTransHeader)) {
                throw new BusinessException(Constants.ValidationCode.data_not_found);
            }

            currencyId = arTransHeader.getFromCurrencyId();
            customerId = arTransHeader.getCustomerId();
            printDataDTO = MapperUtils.map(arTransHeader, PrintDebitAndCreditDTO.class);

            if (printDataDTO.getModuleId() == 2L) {
                CustomerDTO customerDTO = erpMdModuleService.findCustomerDTOById(cid, uid, customerId);
                if (ObjectUtils.isNotEmpty(customerDTO)) {
                    payerName = customerDTO.getAccountName();
                    payerAddress = customerDTO.getAccountAddress();
                }
            }

            List<ArTransDetails> arTransDetails = arTransDetailsRepo
                    .findAllByCompanyIdAndArTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid, id, Constants.ENTITY_ACTIVE);

            accountIds = CommonUtils.extractSetValues(arTransDetails, ArTransDetails::getAccountId);

            List<ArTransDetailsDTO> arTransDetailsDTOs = ArTransDetails.toDTOs(arTransDetails);
            printDataDTO.setArTransDetailDTOs(arTransDetailsDTOs);
        } else if (type.equalsIgnoreCase(TYPE_AP)) {
            ApTransHeader apTransHeader = apTransHeaderRepo.findByCompanyIdAndId(cid, id).orElse(null);
            if (ObjectUtils.isEmpty(apTransHeader)) {
                throw new BusinessException(Constants.ValidationCode.data_not_found);
            }

            currencyId = apTransHeader.getFromCurrencyId();
            vendorId = apTransHeader.getVendorId();
            printDataDTO = MapperUtils.map(apTransHeader, PrintDebitAndCreditDTO.class);

            if (printDataDTO.getModuleId() == 5L) {
                VendorDTO vendorDTO = erpMdModuleService.findVendorDTOById(cid, uid, vendorId);
                if (ObjectUtils.isNotEmpty(vendorDTO)) {
                    payerName = vendorDTO.getVendorName();
                    payerAddress = vendorDTO.getAddress1();
                }
            }

            List<ApTransDetails> apTransDetails = apTransDetailsRepo
                    .findAllByCompanyIdAndApTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid, id, Constants.ENTITY_ACTIVE);

            accountIds = CommonUtils.extractSetValues(apTransDetails, ApTransDetails::getAccountId);

            List<ApTransDetailDTO> apTransDetailsDTOs = ApTransDetails.toDTOs(apTransDetails);
            printDataDTO.setApTransDetailDTOs(apTransDetailsDTOs);
        } else {
            throw new BusinessException(Constants.ValidationCode.data_not_found);
        }

        printDataDTO.setPayerName(payerName);
        printDataDTO.setPayerAddress(payerAddress);
        printDataDTO.setCurrencyId(currencyId);

        if (ObjectUtils.isNotEmpty(printDataDTO.getCurrencyId())) {
            List<CompanyCodeDTO> companyCodeDTOs = erpMdModuleService.getListCompanyCode(cid, uid);
            CompanyCodeDTO companyCodeDTO = CommonUtils.findFirst(
                    companyCodeDTOs,
                    item -> Objects.equals(item.getLocalCurrencyId(), printDataDTO.getCurrencyId())
            );
            if (ObjectUtils.isEmpty(companyCodeDTO)) {
                companyCodeDTO = CommonUtils.findFirst(
                        companyCodeDTOs,
                        item -> Objects.equals(item.getCompanyId(), cid)
                );
            }

            if (ObjectUtils.isNotEmpty(companyCodeDTO)) {
                printDataDTO.setCompanyCodeDTO(companyCodeDTO);
                printDataDTO.setCurrencyLocalId(companyCodeDTO.getLocalCurrencyId());
            }
        }

        List<Long> currencyIds = Stream.of(
                        printDataDTO.getCurrencyId(),
                        printDataDTO.getCurrencyLocalId())
                .filter(Objects::nonNull)
                .collect(Collectors.toList());

        List<UnitDTO> currencyDTOs = erpMdModuleService.getListUnitDTOByIds(cid, uid, currencyIds);

        Map<Long, UnitDTO> currencyDTOByMap = CommonUtils.collectToMap(
                currencyDTOs,
                UnitDTO::getId,
                Function.identity(),
                Comparator.comparing(UnitDTO::getCode).reversed()
        );

        UnitDTO currencyLocalDTO = currencyDTOByMap.getOrDefault(printDataDTO.getCurrencyLocalId(), null);
        if (ObjectUtils.isNotEmpty(currencyLocalDTO)) {
            printDataDTO.setCurrencyLocalDTO(currencyLocalDTO);
        }

        UnitDTO currencyDTO = currencyDTOByMap.getOrDefault(printDataDTO.getCurrencyId(), null);
        if (ObjectUtils.isNotEmpty(currencyDTO)) {
            currencyName = currencyDTO.getName();
            printDataDTO.setCurrencyDTO(currencyDTO);
        }

        List<ErpAccountDTO> ErpAccountDTOs = erpMdModuleService.listAccountByIds(cid, uid, accountIds);
        Map<String, Object> accountBankMap = ErpAccountDTOs
                .stream()
                .filter(o -> o.getAccountType() == 4 && ObjectUtils.isNotEmpty(o.getHouseBankId()))
                .map(item -> {
                    Map<String, Object> dataMap = new LinkedHashMap<>();
                    dataMap.put("accountId", item.getId());
                    dataMap.put("accountCode", item.getAccountCode());
                    dataMap.put("houseBankId", item.getHouseBankId());
                    return dataMap;
                })
                .max(Comparator.comparing(o -> String.valueOf(o.get("accountCode"))))
                .orElse(null);

        if (ObjectUtils.isNotEmpty(accountBankMap)) {
            Long accountId = MapUtils.getLong(accountBankMap, "accountId", null);
            String accountCode = MapUtils.getString(accountBankMap, "accountCode", null);
            Long houseBankId = MapUtils.getLong(accountBankMap, "houseBankId", null);

            List<HouseBankDTO> houseBankDTOs = erpMdModuleService.getHouseBankDTOs(cid, uid);
            HouseBankDTO houseBankDTO = CommonUtils.findFirst(
                    houseBankDTOs,
                    item -> Objects.equals(item.getId(), houseBankId)
            );

            if (ObjectUtils.isNotEmpty(houseBankDTO)) {
                BankDTO bankDTO = erpMdModuleService.findBankDTOById(cid, uid, houseBankDTO.getBankId());

                printDataDTO.setBankName(ObjectUtils.isNotEmpty(bankDTO) ? bankDTO.getBankName() : StringUtils.EMPTY);
                printDataDTO.setBankAccountId(houseBankDTO.getBankAccount());
            }
            printDataDTO.setAccountCode(accountCode);
            printDataDTO.setAccountId(accountId);
        }

        List<OffsettingAccountItem> offsettingAccountItems = offsettingItemRepo
                .findDataForPrintAPAR(cid, printDataDTO.getId(), Constants.ENTITY_ACTIVE)
                .orElse(Collections.emptyList());
        List<OffsettingAccountItemPrintDTO> offsettingPrintDTOs = MapperUtils.map(offsettingAccountItems, OffsettingAccountItemPrintDTO.class);
        for (OffsettingAccountItemPrintDTO dto : offsettingPrintDTOs) {
            if (dto.getPostingType() == 1 || dto.getPostingType() == 2) {
                dto.setAmountOfMoney2(dto.getTransactionAmount());
                dto.setAmountOfMoney3(dto.getLocalAmount());
            }
            if (dto.getPostingType() == 3) {
                BigDecimal transactionAmount = dto.getTransactionAmount();
                BigDecimal negativeAmount = transactionAmount.multiply(BigDecimal.valueOf(-1));
                dto.setAmountOfMoney2(negativeAmount);
                dto.setAmountOfMoney3(dto.getLocalAmount());
            }
        }

        // Moc sang GL de lay thong tin Loanh quanh
        GlTransHeader glTransHeader = glTransHeaderRepo
                .findByCompanyIdAndStatusAndFuncId(cid, Constants.ENTITY_ACTIVE, printDataDTO.getId())
                .orElse(null);
        if (ObjectUtils.isNotEmpty(glTransHeader)) {
            List<GlTransDetails> glTransDetails = glTransDetailsRepo
                    .findAllByCompanyIdAndGlTransHeaderIdAndAccountIdAndStatus(
                            cid, glTransHeader.getId(), printDataDTO.getAccountId(), Constants.ENTITY_ACTIVE
                    )
                    .orElse(new ArrayList<>());

            BigDecimal money = CommonUtils.sumValue(
                    glTransDetails,
                    item -> item.getTransactionAmount().abs(),
                    BigDecimal::add
            );
            printDataDTO.setAmountInWords(
                    GlTransHeaderService.NumberToVietnameseWords.convert(money) + " " + currencyName
            );
            printDataDTO.setAmountOfMoney1(money);
        }

        printDataDTO.setOffsettingAccountItemPrintDTO(offsettingPrintDTOs);

        return printDataDTO;
    }

    public TransHeaderPrintDTO printTrans(Long cid, String uid, Long id, String type) {
        TransHeaderPrintDTO transHeaderPrintDTO = new TransHeaderPrintDTO();

        if (type.equalsIgnoreCase(TYPE_AR)) {
            ArTransHeader arTransHeader = arTransHeaderRepo.findByCompanyIdAndId(cid, id).orElse(null);
            if (ObjectUtils.isEmpty(arTransHeader)) {
                throw new BusinessException(Constants.ValidationCode.data_not_found);
            }

            if (arTransHeader.getModuleId() == 2L) {
                transHeaderPrintDTO = printTransAR(cid, uid, arTransHeader);
            }
        } else if (type.equalsIgnoreCase(TYPE_AP)) {
            ApTransHeader apTransHeader = apTransHeaderRepo.findByCompanyIdAndId(cid, id).orElse(null);
            if (ObjectUtils.isEmpty(apTransHeader)) {
                throw new BusinessException(Constants.ValidationCode.data_not_found);
            }

            if (apTransHeader.getModuleId() == 5L) {
                transHeaderPrintDTO = printTransAP(cid, uid, apTransHeader);
            }
        } else {
            throw new BusinessException(Constants.ValidationCode.data_not_found);
        }

        if (ObjectUtils.isNotEmpty(transHeaderPrintDTO.getCurrencyId())) {
            Long currencyId = transHeaderPrintDTO.getCurrencyId();
            List<CompanyCodeDTO> companyCodeDTOs = erpMdModuleService.getListCompanyCode(cid, uid);
            CompanyCodeDTO companyCodeDTO = CommonUtils.findFirst(
                    companyCodeDTOs,
                    item -> Objects.equals(item.getLocalCurrencyId(), currencyId)
            );
            transHeaderPrintDTO.setCompanyCodeDTO(companyCodeDTO);
        }

        return transHeaderPrintDTO;
    }

    private TransHeaderPrintDTO printTransAR(Long cid, String uid, ArTransHeader arTransHeader) {
        Long transHeaderId = arTransHeader.getId();

        List<ArTransDetails> arTransDetails = arTransDetailsRepo
                .findAllByCompanyIdAndArTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid, transHeaderId, Constants.ENTITY_ACTIVE);

        Map<Boolean, List<ArTransDetails>> arTransDetailsByMap = arTransDetails
                .stream()
                .collect(Collectors.partitioningBy(d -> d.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)));

        List<ArTransDetails> arDebitTransDetails = arTransDetailsByMap.get(true);
        List<ArTransDetails> arCreditTransDetails = arTransDetailsByMap.get(false);

        BigDecimal sumPaymentBase = CommonUtils.sumValue(
                arCreditTransDetails,
                ArTransDetails::getBaseAmount,
                BigDecimal::add
        );

        BigDecimal sumPaymentLocal = CommonUtils.sumValue(
                arCreditTransDetails,
                ArTransDetails::getLocalAmount,
                BigDecimal::add
        );

        BigDecimal sumReceiptBase = CommonUtils.sumValue(
                arDebitTransDetails,
                ArTransDetails::getBaseAmount,
                BigDecimal::add
        );

        BigDecimal sumReceiptLocal = CommonUtils.sumValue(
                arDebitTransDetails,
                ArTransDetails::getLocalAmount,
                BigDecimal::add
        );

        Set<Long> accountIds = CommonUtils.extractSetValues(arTransDetails, ArTransDetails::getAccountId);
        List<ErpAccountDTO> ErpAccountDTOs = erpMdModuleService.listAccountByIds(cid, uid, accountIds);
        Map<Long, ErpAccountDTO> ErpAccountDTOMap = CommonUtils.collectToMap(
                ErpAccountDTOs,
                ErpAccountDTO::getId,
                Function.identity(),
                Comparator.comparing(ErpAccountDTO::getCreateDate).reversed()
        );

        TransHeaderPrintDTO transHeaderPrintDTO = new TransHeaderPrintDTO();
        transHeaderPrintDTO.setDocumentNumber(Objects.requireNonNull(arTransHeader.getDocumentNumber()));
        transHeaderPrintDTO.setDocDate(Objects.requireNonNull(arTransHeader.getDocDate()));
        transHeaderPrintDTO.setPrintFormatId(arTransHeader.getPrintFormatId());
        transHeaderPrintDTO.setPrintFormat(arTransHeader.getPrintFormatNumber());
        transHeaderPrintDTO.setDescription(arTransHeader.getDescription());
        transHeaderPrintDTO.setExchangeRate(arTransHeader.getExchangeRate());
        transHeaderPrintDTO.setCurrencyId(arTransHeader.getFromCurrencyId());
        transHeaderPrintDTO.setPostingDate(arTransHeader.getPostingDate());

        if (ObjectUtils.isNotEmpty(arDebitTransDetails)) {
            List<ErpAccountDTO> findErpAccountDTOs = arDebitTransDetails
                    .stream()
                    .filter(o -> ObjectUtils.isNotEmpty(o.getAccountId())
                            && ErpAccountDTOMap.containsKey(o.getAccountId()))
                    .map(item -> ErpAccountDTOMap.get(item.getAccountId()))
                    .toList();
            transHeaderPrintDTO.setAccountDebit(findErpAccountDTOs);
        }

        if (ObjectUtils.isNotEmpty(arCreditTransDetails)) {
            List<ErpAccountDTO> findErpAccountDTOs = arCreditTransDetails
                    .stream()
                    .filter(o -> ObjectUtils.isNotEmpty(o.getAccountId())
                            && ErpAccountDTOMap.containsKey(o.getAccountId()))
                    .map(item -> ErpAccountDTOMap.get(item.getAccountId()))
                    .toList();
            transHeaderPrintDTO.setAccountCredit(findErpAccountDTOs);
        }

        if (ObjectUtils.isNotEmpty(arTransHeader.getCustomerId())) {
            CustomerDTO customerDTO = erpMdModuleService.findCustomerDTOById(cid, uid, arTransHeader.getCustomerId());
            transHeaderPrintDTO.setVendorId(arTransHeader.getCustomerId());

            if (ObjectUtils.isNotEmpty(customerDTO)) {
                transHeaderPrintDTO.setVendorName(customerDTO.getAccountName());
                transHeaderPrintDTO.setAddress(customerDTO.getAccountAddress());
            }
        }

        transHeaderPrintDTO.setSumPaymentBase(sumPaymentBase);
        transHeaderPrintDTO.setSumPaymentLocal(sumPaymentLocal);
        transHeaderPrintDTO.setSumReceiptBase(sumReceiptBase);
        transHeaderPrintDTO.setSumReceiptLocal(sumReceiptLocal);

        return transHeaderPrintDTO;
    }

    private TransHeaderPrintDTO printTransAP(Long cid, String uid, ApTransHeader apTransHeader) {
        Long transHeaderId = apTransHeader.getId();

        List<ApTransDetails> apTransDetails = apTransDetailsRepo
                .findAllByCompanyIdAndApTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid, transHeaderId, Constants.ENTITY_ACTIVE);

        Map<Boolean, List<ApTransDetails>> apTransDetailsByMap = apTransDetails
                .stream()
                .collect(Collectors.partitioningBy(d -> d.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)));

        List<ApTransDetails> apDebitTransDetails = apTransDetailsByMap.get(true);
        List<ApTransDetails> apCreditTransDetails = apTransDetailsByMap.get(false);

        BigDecimal sumPaymentBase = CommonUtils.sumValue(
                apCreditTransDetails,
                ApTransDetails::getBaseAmount,
                BigDecimal::add
        );

        BigDecimal sumPaymentLocal = CommonUtils.sumValue(
                apCreditTransDetails,
                ApTransDetails::getLocalAmount,
                BigDecimal::add
        );

        BigDecimal sumReceiptBase = CommonUtils.sumValue(
                apDebitTransDetails,
                ApTransDetails::getBaseAmount,
                BigDecimal::add
        );

        BigDecimal sumReceiptLocal = CommonUtils.sumValue(
                apDebitTransDetails,
                ApTransDetails::getLocalAmount,
                BigDecimal::add
        );

        Set<Long> accountIds = CommonUtils.extractSetValues(apTransDetails, ApTransDetails::getAccountId);
        List<ErpAccountDTO> ErpAccountDTOs = erpMdModuleService.listAccountByIds(cid, uid, accountIds);
        Map<Long, ErpAccountDTO> ErpAccountDTOMap = CommonUtils.collectToMap(
                ErpAccountDTOs,
                ErpAccountDTO::getId,
                Function.identity(),
                Comparator.comparing(ErpAccountDTO::getCreateDate).reversed()
        );

        TransHeaderPrintDTO transHeaderPrintDTO = new TransHeaderPrintDTO();
        transHeaderPrintDTO.setDocumentNumber(Objects.requireNonNull(apTransHeader.getDocumentNumber()));
        transHeaderPrintDTO.setDocDate(Objects.requireNonNull(apTransHeader.getDocDate()));
        transHeaderPrintDTO.setPrintFormatId(apTransHeader.getPrintFormatId());
        transHeaderPrintDTO.setPrintFormat(apTransHeader.getPrintFormatNumber());
        transHeaderPrintDTO.setDescription(apTransHeader.getDescription());
        transHeaderPrintDTO.setExchangeRate(apTransHeader.getExchangeRate());
        transHeaderPrintDTO.setCurrencyId(apTransHeader.getFromCurrencyId());
        transHeaderPrintDTO.setPostingDate(apTransHeader.getPostingDate());

        if (ObjectUtils.isNotEmpty(apDebitTransDetails)) {
            List<ErpAccountDTO> findErpAccountDTOs = apDebitTransDetails
                    .stream()
                    .filter(o -> ObjectUtils.isNotEmpty(o.getAccountId())
                            && ErpAccountDTOMap.containsKey(o.getAccountId()))
                    .map(item -> ErpAccountDTOMap.get(item.getAccountId()))
                    .toList();
            transHeaderPrintDTO.setAccountDebit(findErpAccountDTOs);
        }

        if (ObjectUtils.isNotEmpty(apCreditTransDetails)) {
            List<ErpAccountDTO> findErpAccountDTOs = apCreditTransDetails
                    .stream()
                    .filter(o -> ObjectUtils.isNotEmpty(o.getAccountId())
                            && ErpAccountDTOMap.containsKey(o.getAccountId()))
                    .map(item -> ErpAccountDTOMap.get(item.getAccountId()))
                    .toList();
            transHeaderPrintDTO.setAccountCredit(findErpAccountDTOs);
        }

        if (ObjectUtils.isNotEmpty(apTransHeader.getVendorId())) {
            VendorDTO vendorDTO = erpMdModuleService.findVendorDTOById(cid, uid, apTransHeader.getVendorId());
            transHeaderPrintDTO.setVendorId(apTransHeader.getVendorId());

            if (ObjectUtils.isNotEmpty(vendorDTO)) {
                transHeaderPrintDTO.setVendorName(vendorDTO.getVendorName());
                transHeaderPrintDTO.setAddress(vendorDTO.getAddress1());
            }
        }

        transHeaderPrintDTO.setSumPaymentBase(sumPaymentBase);
        transHeaderPrintDTO.setSumPaymentLocal(sumPaymentLocal);
        transHeaderPrintDTO.setSumReceiptBase(sumReceiptBase);
        transHeaderPrintDTO.setSumReceiptLocal(sumReceiptLocal);

        return transHeaderPrintDTO;
    }

}
