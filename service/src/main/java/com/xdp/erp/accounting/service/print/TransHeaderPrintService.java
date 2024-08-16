package com.xdp.erp.accounting.service.print;

import com.xdp.erp.accounting.dto.ApTransDetailDTO;
import com.xdp.erp.accounting.dto.ArTransDetailsDTO;
import com.xdp.erp.accounting.dto.OffsettingAccountItemPrintDTO;
import com.xdp.erp.accounting.dto.PrintDebitAndCreditDTO;
import com.xdp.erp.accounting.model.*;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.service.GlTransHeaderService;
import com.xdp.erp.accounting.utils.CommonUtils;
import com.xdp.erp.md.share.dto.*;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MapperUtils;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import static com.xdp.erp.md.share.utils.ErrorUtil.errorMessage;

@Service
@RequiredArgsConstructor
@Transactional
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class TransHeaderPrintService {

    static final String TYPE_AR = "AR";
    static final String TYPE_AP = "AP";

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
        BigDecimal money;

        if (type.equalsIgnoreCase(TYPE_AR)) {
            ArTransHeader arTransHeader = arTransHeaderRepo.findByCompanyIdAndId(cid, id).orElse(null);
            if (ObjectUtils.isEmpty(arTransHeader)) {
                throw new BusinessException(errorMessage("common.data.not_found"));
            }

            currencyId = arTransHeader.getFromCurrencyId();
            customerId = arTransHeader.getCustomerId();
            printDataDTO = MapperUtils.map(arTransHeader, PrintDebitAndCreditDTO.class);

            if (printDataDTO.getModuleId() == 2L) {
                CustomerDTO customerDTO = erpMdModuleService.findCustomerDTOById(cid, uid, customerId);
                if (ObjectUtils.isNotEmpty(customerDTO)) {
                    payerName = customerDTO.getCustomerName();
                    payerAddress = customerDTO.getAddress1();
                }
            }

            List<ArTransDetails> arTransDetails = arTransDetailsRepo
                    .findAllByCompanyIdAndArTransHeaderIdAndStatus(cid, id, Constants.ENTITY_ACTIVE);

            accountIds = CommonUtils.extractSetValues(arTransDetails, ArTransDetails::getAccountId);

            money = arTransDetails
                    .stream()
                    .map(item -> Optional.ofNullable(item.getTransferAmount()).orElse(BigDecimal.ZERO))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            List<ArTransDetailsDTO> arTransDetailsDTOs = ArTransDetails.toDTOs(arTransDetails);
            printDataDTO.setArTransDetailDTOs(arTransDetailsDTOs);
        } else if (type.equalsIgnoreCase(TYPE_AP)) {
            ApTransHeader apTransHeader = apTransHeaderRepo.findByCompanyIdAndId(cid, id).orElse(null);
            if (ObjectUtils.isEmpty(apTransHeader)) {
                throw new BusinessException(errorMessage("common.data.not_found"));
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
                    .findAllByCompanyIdAndApTransHeaderIdAndStatus(cid, id, Constants.ENTITY_ACTIVE);

            accountIds = CommonUtils.extractSetValues(apTransDetails, ApTransDetails::getAccountId);

            money = apTransDetails
                    .stream()
                    .map(item -> Optional.ofNullable(item.getTransferAmount()).orElse(BigDecimal.ZERO))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            List<ApTransDetailDTO> apTransDetailsDTOs = ApTransDetails.toDTOs(apTransDetails);
            printDataDTO.setApTransDetailDTOs(apTransDetailsDTOs);
        } else {
            throw new BusinessException("common.data.not_found");
        }

        printDataDTO.setPayerName(payerName);
        printDataDTO.setPayerAddress(payerAddress);
        printDataDTO.setCurrencyId(currencyId);

        List<CompanyCodeDTO> companyCodeDTOs = erpMdModuleService.getListCompanyCode(cid, uid);
        CompanyCodeDTO companyCodeDTO = CommonUtils.findFirst(
                companyCodeDTOs,
                item -> Objects.equals(item.getLocalCurrencyId(), printDataDTO.getCurrencyId())
        );
        if (ObjectUtils.isNotEmpty(companyCodeDTO)) {
            printDataDTO.setCompanyCodeDTO(companyCodeDTO);
            printDataDTO.setCurrencyLocalId(companyCodeDTO.getLocalCurrencyId());
        }

        CurrencyDTO currencyDTO = erpMdModuleService.findCurrencyDTOById(cid, uid, printDataDTO.getCurrencyId());
        if (ObjectUtils.isNotEmpty(currencyDTO)) {
            currencyName = currencyDTO.getCurrencyName();
            printDataDTO.setCurrencyDTO(currencyDTO);
        }

        List<AccountDTO> accountDTOs = erpMdModuleService.listAccountByIds(cid, uid, accountIds);
        String accountCode = accountDTOs
                .stream()
                .map(AccountDTO::getAccountCode)
                .max(String::compareTo)
                .orElse(null);
        if (ObjectUtils.isNotEmpty(accountCode)) {
            List<HouseBankDTO> houseBankDTOs = erpMdModuleService.getHouseBankDTOs(cid, uid);
            HouseBankDTO houseBankDTO = CommonUtils.findFirst(
                    houseBankDTOs,
                    item -> item.getBankAccount().equalsIgnoreCase(accountCode)
            );

            if (ObjectUtils.isNotEmpty(houseBankDTO)) {
                BankDTO bankDTO = erpMdModuleService.findBankDTOById(cid, uid, houseBankDTO.getBankId());

                printDataDTO.setBankName(ObjectUtils.isNotEmpty(bankDTO) ? bankDTO.getBankName() : StringUtils.EMPTY);
                printDataDTO.setBankAccount(houseBankDTO.getBankAccount());
            }
        }

        if (money.compareTo(BigDecimal.ZERO) < 0) {
            money = money.multiply(BigDecimal.valueOf(-1));
        }

        printDataDTO.setAmountInWords(
                GlTransHeaderService.NumberToVietnameseWords.convert(money) + " " + currencyName
        );
        printDataDTO.setAmountOfMoney1(money);
        printDataDTO.setAmountInWords(GlTransHeaderService.NumberToVietnameseWords.convert(money) + " " + currencyName);

        List<OffsettingAccountItem> offsettingAccountItems = offsettingItemRepo
                .findAllByTransHeaderIdAndCompanyIdAndStatus(id, cid, Constants.ENTITY_ACTIVE);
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
        printDataDTO.setOffsettingAccountItemPrintDTO(offsettingPrintDTOs);

        return printDataDTO;
    }

}
