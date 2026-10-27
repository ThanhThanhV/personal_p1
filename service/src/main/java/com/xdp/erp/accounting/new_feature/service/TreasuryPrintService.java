package com.xdp.erp.accounting.new_feature.service;

import com.xdp.erp.accounting.new_feature.dto.TreasuryHeaderPrintDTO;
import com.xdp.erp.accounting.new_feature.model.TreasuryDetails;
import com.xdp.erp.accounting.new_feature.model.TreasuryHeader;
import com.xdp.erp.accounting.new_feature.repo.TreasuryDetailsRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryHeaderRepo;
import com.xdp.erp.accounting.repo.OffsettingItemRepo;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.utils.CommonUtils;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.erp.CompanyCodeDTO;
import com.xdp.md.sdk.dto.erp.ErpAccountDTO;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class TreasuryPrintService {

    final ErpMdModuleService erpMdModuleService;
    final OffsettingItemRepo offsettingItemRepo;
    final TreasuryHeaderRepo treasuryHeaderRepo;
    final TreasuryDetailsRepo treasuryDetailsRepo;


    public TreasuryHeaderPrintDTO print(Long cid, String uid, Long id, String type) {
        TreasuryHeaderPrintDTO transHeaderPrintDTO = new TreasuryHeaderPrintDTO();


        TreasuryHeader treasuryTransHeader = treasuryHeaderRepo.findByCompanyIdAndId(cid, id).orElse(null);
            if (ObjectUtils.isEmpty(treasuryTransHeader)) {
                throw new BusinessException(Constants.ValidationCode.data_not_found);
            }


                transHeaderPrintDTO = printTreasuryHeader(cid, uid, treasuryTransHeader);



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

    private TreasuryHeaderPrintDTO printTreasuryHeader(Long cid, String uid, TreasuryHeader treasuryTransHeader) {
        Long transHeaderId = treasuryTransHeader.getId();

        List<TreasuryDetails> arTransDetails = treasuryDetailsRepo
                .findAllByCompanyIdAndTreasuryHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid, transHeaderId, Constants.ENTITY_ACTIVE);

        Map<Boolean, List<TreasuryDetails>> arTransDetailsByMap = arTransDetails
                .stream()
                .collect(Collectors.partitioningBy(d -> d.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)));

        List<TreasuryDetails> treasuryDebitTransDetails = arTransDetailsByMap.get(true);
        List<TreasuryDetails> treasuryCreditTransDetails = arTransDetailsByMap.get(false);

        BigDecimal sumPaymentBase = CommonUtils.sumValue(
                treasuryCreditTransDetails,
                TreasuryDetails::getBaseAmount,
                BigDecimal::add
        );

        BigDecimal sumPaymentLocal = CommonUtils.sumValue(
                treasuryCreditTransDetails,
                TreasuryDetails::getLocalAmount,
                BigDecimal::add
        );

        BigDecimal sumReceiptBase = CommonUtils.sumValue(
                treasuryDebitTransDetails,
                TreasuryDetails::getBaseAmount,
                BigDecimal::add
        );

        BigDecimal sumReceiptLocal = CommonUtils.sumValue(
                treasuryDebitTransDetails,
                TreasuryDetails::getLocalAmount,
                BigDecimal::add
        );

        Set<Long> accountIds = CommonUtils.extractSetValues(arTransDetails, TreasuryDetails::getAccountId);
        List<ErpAccountDTO> ErpAccountDTOs = erpMdModuleService.listAccountByIds(cid, uid, accountIds);
        Map<Long, ErpAccountDTO> ErpAccountDTOMap = CommonUtils.collectToMap(
                ErpAccountDTOs,
                ErpAccountDTO::getId,
                Function.identity(),
                Comparator.comparing(ErpAccountDTO::getCreateDate).reversed()
        );

        TreasuryHeaderPrintDTO transHeaderPrintDTO = new TreasuryHeaderPrintDTO();
        transHeaderPrintDTO.setDocumentNumber(Objects.requireNonNull(treasuryTransHeader.getDocumentNumber()));
        transHeaderPrintDTO.setDocDate(Objects.requireNonNull(treasuryTransHeader.getDocDate()));
        //transHeaderPrintDTO.setPrintFormatId(treasuryTransHeader.getPrintFormatId());
        //transHeaderPrintDTO.setPrintFormat(treasuryTransHeader.getPrintFormatNumber());
        transHeaderPrintDTO.setDescription(treasuryTransHeader.getDescription());
        transHeaderPrintDTO.setExchangeRate(treasuryTransHeader.getExchangeRate());
        transHeaderPrintDTO.setCurrencyId(treasuryTransHeader.getCurrencyId());
        transHeaderPrintDTO.setPostingDate(treasuryTransHeader.getPostingDate());

        if (ObjectUtils.isNotEmpty(treasuryDebitTransDetails)) {
            
            List<ErpAccountDTO> findErpAccountDTOs = treasuryDebitTransDetails
                    .stream()
                    .filter(o -> ObjectUtils.isNotEmpty(o.getAccountId())
                            && ErpAccountDTOMap.containsKey(o.getAccountId()))
                    .map(item -> ErpAccountDTOMap.get(item.getAccountId()))
                    .toList();
            transHeaderPrintDTO.setAccountDebit(findErpAccountDTOs);
        }

        if (ObjectUtils.isNotEmpty(treasuryCreditTransDetails)) {
            List<ErpAccountDTO> findErpAccountDTOs = treasuryCreditTransDetails
                    .stream()
                    .filter(o -> ObjectUtils.isNotEmpty(o.getAccountId())
                            && ErpAccountDTOMap.containsKey(o.getAccountId()))
                    .map(item -> ErpAccountDTOMap.get(item.getAccountId()))
                    .toList();
            transHeaderPrintDTO.setAccountCredit(findErpAccountDTOs);
        }

       /* if (ObjectUtils.isNotEmpty(treasuryTransHeader.getCustomerId())) {
            CustomerDTO customerDTO = erpMdModuleService.findCustomerDTOById(cid, uid, treasuryTransHeader.getCustomerId());
            transHeaderPrintDTO.setVendorId(treasuryTransHeader.getCustomerId());

            if (ObjectUtils.isNotEmpty(customerDTO)) {
                transHeaderPrintDTO.setVendorName(customerDTO.getAccountName());
                transHeaderPrintDTO.setAddress(customerDTO.getAccountAddress());
            }
        }*/

        transHeaderPrintDTO.setSumPaymentBase(sumPaymentBase);
        transHeaderPrintDTO.setSumPaymentLocal(sumPaymentLocal);
        transHeaderPrintDTO.setSumReceiptBase(sumReceiptBase);
        transHeaderPrintDTO.setSumReceiptLocal(sumReceiptLocal);

        return transHeaderPrintDTO;
    }


}
