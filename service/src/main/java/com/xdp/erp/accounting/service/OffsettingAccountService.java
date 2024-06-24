package com.xdp.erp.accounting.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.dto.DocumentOffsettingDTO;
import com.xdp.erp.accounting.dto.OffsettingAccountItemDTO;
import com.xdp.erp.accounting.dto.ResultAutoOffsetDTO;
import com.xdp.erp.accounting.dto.oldMd.GlTransDetailsDTO;
import com.xdp.erp.accounting.dto.reportDetailAccount.DetailAccountDTO;
import com.xdp.erp.accounting.model.GlTransDetails;
import com.xdp.erp.accounting.model.GlTransHeader;
import com.xdp.erp.accounting.model.OffsettingAccountHeader;
import com.xdp.erp.accounting.model.OffsettingAccountItem;
import com.xdp.erp.accounting.repo.GlTransDetailsRepo;
import com.xdp.erp.accounting.repo.GlTransHeaderRepo;
import com.xdp.erp.accounting.repo.OffsettingHeaderRepo;
import com.xdp.erp.accounting.repo.OffsettingItemRepo;
import com.xdp.erp.accounting.request.OffsettingAccountItemRequest;
import com.xdp.erp.accounting.request.OffsettingDocumentRequest;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

import static com.xdp.erp.md.share.utils.ErrorUtil.errorMessage;

@Service
public class OffsettingAccountService {
    private final GlTransHeaderRepo transHeaderRepo;

    private final GlTransDetailsRepo transDetailsRepo;

    private final OffsettingHeaderRepo offsettingHeaderRepo;

    private final OffsettingItemRepo offsettingItemRepo;

    private final ErpMdModuleService mdModuleService;

    private final ObjectMapper objectMapper;

    public OffsettingAccountService(GlTransHeaderRepo transHeaderRepo, GlTransDetailsRepo transDetailsRepo, OffsettingHeaderRepo offsettingHeaderRepo, OffsettingItemRepo offsettingItemRepo, ErpMdModuleService mdModuleService, ObjectMapper objectMapper) {
        this.transHeaderRepo = transHeaderRepo;
        this.transDetailsRepo = transDetailsRepo;
        this.offsettingHeaderRepo = offsettingHeaderRepo;
        this.offsettingItemRepo = offsettingItemRepo;
        this.mdModuleService = mdModuleService;
        this.objectMapper = objectMapper;
    }

    public Page<DocumentOffsettingDTO> getDocumentOffsetting(Long cid, String uid, String key,
                                                             Date fromDate, Date toDate,
                                                             String documentNumber,
                                                             String documentTypeId,
                                                             Integer offsetStatus,
                                                             String createdBy,
                                                             Pageable pageable) {
        var documentTypeIdsToQuery = new ArrayList<Long>();

        for (String x : documentTypeId.split(",")) {
            documentTypeIdsToQuery.add(Long.parseLong(x));
        }

        Page<DocumentOffsettingDTO> documentOffsettingDTOS = offsettingHeaderRepo
                .getDocumentOffsetting(cid, key, fromDate, toDate, Constants.TRANSACTION_HEADER_STATUS.approved.v(), documentNumber,
                        documentTypeIdsToQuery, createdBy, offsetStatus,  pageable);
        for (DocumentOffsettingDTO documentOffsettingDTO : documentOffsettingDTOS) {
            if (offsettingHeaderRepo.existByTransHeaderIdAndOffsetStatus(documentOffsettingDTO.getTransHeaderId(), Constants.ENTITY_ACTIVE)) {
                documentOffsettingDTO.setStatusOffsetting(1);
            } else {
                documentOffsettingDTO.setStatusOffsetting(0);
            }
        }
        return documentOffsettingDTOS;
    }

    public DocumentOffsettingDTO getDocumentOffsettingDetail(Long cid, String uid, Long transHeaderId) {
        DocumentOffsettingDTO documentOffsettingDTO = offsettingHeaderRepo
                .getDocumentOffsettingDetail(cid, transHeaderId, Constants.TRANSACTION_HEADER_STATUS.approved.v());
        if(documentOffsettingDTO == null) {
            throw new BusinessException("offsetting_not_found");
        }
        if (offsettingHeaderRepo.existByTransHeaderIdAndOffsetStatus(documentOffsettingDTO.getTransHeaderId(), Constants.ENTITY_ACTIVE)) {
            documentOffsettingDTO.setStatusOffsetting(1);
        } else {
            documentOffsettingDTO.setStatusOffsetting(0);
        }

        OffsettingAccountHeader offsettingAccountHeader = offsettingHeaderRepo
                .findByCompanyIdAndTransHeaderId(cid, documentOffsettingDTO.getTransHeaderId());
        if (offsettingAccountHeader != null) {
            documentOffsettingDTO.setUpdateBy(offsettingAccountHeader.getCreateBy());
            documentOffsettingDTO.setUpdateDate(offsettingAccountHeader.getCreateDate());
        }
        List<GlTransDetails> transDetailsDTOList = transDetailsRepo
                .findAllByCompanyIdAndGlTransHeaderIdAndStatus(cid, documentOffsettingDTO.getTransHeaderId(), Constants.ENTITY_ACTIVE);
        List<GlTransDetailsDTO> transDetailsDTOS = transDetailsDTOList.stream()
//                .peek(td -> {
//                    if (td.getReferenceItemId() == null) {
//                        throw new BusinessException("reference_item_id_not_found");
//                    }
//                })
                .map(glTransDetails -> objectMapper.convertValue(glTransDetails, GlTransDetailsDTO.class))
                .collect(Collectors.toList());
        documentOffsettingDTO.setTransDetailsDTOList(transDetailsDTOS);

        List<OffsettingAccountItem> offsettingAccountItems = offsettingItemRepo
                .findByOffsettingAccountId(cid, documentOffsettingDTO.getTransHeaderId());

        List<OffsettingAccountItemDTO> offsettingAccountItemDTOs = offsettingAccountItems.stream()
                .map(dto -> objectMapper.convertValue(dto, OffsettingAccountItemDTO.class))
                .collect(Collectors.toList());
        documentOffsettingDTO.setOffsettingAccountItemDTOS(offsettingAccountItemDTOs);
        return documentOffsettingDTO;
    }

    @Transactional
    public DocumentOffsettingDTO offsettingDocument(Long cid, String uid, OffsettingDocumentRequest offsettingRequest) {
        GlTransHeader glTransHeader = transHeaderRepo.findByCompanyIdAndId(cid, offsettingRequest.getTransHeaderId())
                .orElseThrow(() -> new BusinessException("Transaction header not found"));

        if(offsettingHeaderRepo.existByTransHeaderIdAndOffsetStatus(offsettingRequest.getTransHeaderId(), 1)) {
            throw new BusinessException(errorMessage("offsetting_already_existed"));
        }
        List<GlTransDetails> transDetailsDTOList = transDetailsRepo
                .findAllByCompanyIdAndGlTransHeaderIdAndStatus(cid, glTransHeader.getId(), Constants.ENTITY_ACTIVE);

        List<Long> creditAccounts = transDetailsDTOList.stream()
                .filter(glDetail -> glDetail.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT))
                .map(GlTransDetails::getAccountId)
                .collect(Collectors.toList());

        List<Long> debitAccounts = transDetailsDTOList.stream()
                .filter(glDetail -> glDetail.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT))
                .map(GlTransDetails::getAccountId)
                .collect(Collectors.toList());

        List<OffsettingAccountItemRequest> offsettingAccountItems = offsettingRequest.getOffsettingAccountItems();

        offsettingAccountItems.forEach(o -> {
            if(!creditAccounts.contains(o.getCreditAcct()) || !debitAccounts.contains(o.getDebitAcct())) {
                throw new BusinessException("Invalid offsetting account");
            }
        });
        if(glTransHeader.getPostingType() == null) {
            throw new BusinessException("Invalid posting type");
        }
        validateTotalAmount(transDetailsDTOList, offsettingAccountItems, glTransHeader.getPostingType());

        validateAmountPerAccount(transDetailsDTOList, creditAccounts, debitAccounts, offsettingAccountItems, glTransHeader.getPostingType());


        OffsettingAccountHeader offsettingAccountHeader = new OffsettingAccountHeader();
        offsettingAccountHeader.setTransHeaderId(glTransHeader.getId());
        offsettingAccountHeader.setOffsetStatus(1);
        offsettingAccountHeader.setCompanyId(cid);
        offsettingAccountHeader.setCreateBy(uid);
        offsettingAccountHeader.setUpdateBy(uid);

        OffsettingAccountHeader savedOffsetting = offsettingHeaderRepo.save(offsettingAccountHeader);

        for (OffsettingAccountItemRequest itemRequest : offsettingAccountItems) {
            OffsettingAccountItem offsettingAccountItem = new OffsettingAccountItem();
            offsettingAccountItem.setOffsetHeaderId(savedOffsetting.getId());
            offsettingAccountItem.setCreditAcct(itemRequest.getCreditAcct());
            offsettingAccountItem.setDebitAcct(itemRequest.getDebitAcct());
            offsettingAccountItem.setLocalAmount(itemRequest.getLocalAmount());
            offsettingAccountItem.setTransactionAmount(itemRequest.getTransactionAmount());
            offsettingAccountItem.setReferenceCreditId(itemRequest.getReferenceCreditId());
            offsettingAccountItem.setReferenceDebitId(itemRequest.getReferenceDebitId());
            offsettingAccountItem.setCompanyId(cid);
            offsettingAccountItem.setCreateBy(uid);
            offsettingAccountItem.setUpdateBy(uid);
            offsettingAccountItem.setPostingType(glTransHeader.getPostingType());
            offsettingItemRepo.save(offsettingAccountItem);
        }
        return null;
    }

    private void validateTotalAmount(List<GlTransDetails> transDetailsDTOList,
                                     List<OffsettingAccountItemRequest> offsettingAccountItems,
                                     int postingType) {
        BigDecimal totalDebit = transDetailsDTOList.stream()
                .filter(glTransDetails -> glTransDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT))
                .map(GlTransDetails::getLocalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        totalDebit = negateValue(totalDebit, postingType);


        BigDecimal totalDebitRequest = BigDecimal.ZERO;
        for (OffsettingAccountItemRequest itemRequest : offsettingAccountItems) {
            totalDebitRequest = totalDebitRequest.add(itemRequest.getLocalAmount());
        }
        if(totalDebitRequest.compareTo(totalDebit) != 0) {
            throw new BusinessException(errorMessage("invalid_offsetting_total_local_amount"));
        }

        BigDecimal totalTransAmount = transDetailsDTOList.stream()
                .filter(glTransDetails -> glTransDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT))
                .map(GlTransDetails::getTransactionAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        totalTransAmount = negateValue(totalTransAmount, postingType);

        BigDecimal totalTransAmountRequest = BigDecimal.ZERO;
        for (OffsettingAccountItemRequest itemRequest : offsettingAccountItems) {
            totalTransAmountRequest = totalTransAmountRequest.add(itemRequest.getTransactionAmount());
        }
        if(totalTransAmount.compareTo(totalTransAmountRequest) != 0) {
            throw new BusinessException(errorMessage("invalid_offsetting_total_transaction_amount"));
        }
    }

    private BigDecimal negateValue(BigDecimal value, int postingType) {
        if(postingType == Constants.TRANSACTION_POSTING_TYPE.negative.v()) {
            return value.negate();
        }
        return value;
    }

    private void validateAmountPerAccount(List<GlTransDetails> transDetailsDTOList, List<Long> creditAccounts,
                                          List<Long> debitAccounts,
                                          List<OffsettingAccountItemRequest> offsettingAccountItems,
                                          int postingType) {
        Map<Long, BigDecimal> amountRequestPerAccount = new HashMap<>();

        for (OffsettingAccountItemRequest itemRequest : offsettingAccountItems) {
            //tk no
            if(amountRequestPerAccount.containsKey(itemRequest.getDebitAcct())) {
                amountRequestPerAccount.put(itemRequest.getDebitAcct(), amountRequestPerAccount.get(itemRequest.getDebitAcct()).add(itemRequest.getLocalAmount()));
            } else {
                amountRequestPerAccount.put(itemRequest.getDebitAcct(), itemRequest.getLocalAmount());
            }
            //tk co
            if(amountRequestPerAccount.containsKey(itemRequest.getCreditAcct())) {
                amountRequestPerAccount.put(itemRequest.getCreditAcct(),
                        amountRequestPerAccount.get(itemRequest.getCreditAcct()).add(itemRequest.getLocalAmount()));
            } else {
                amountRequestPerAccount.put(itemRequest.getCreditAcct(), itemRequest.getLocalAmount());
            }
        }

        Map<Long, BigDecimal> amountTransDetailPerAccount = new HashMap<>();

        for (GlTransDetails dt : transDetailsDTOList) {
            BigDecimal localAmount = dt.getLocalAmount();
            localAmount = localAmount.abs();

            if(amountTransDetailPerAccount.containsKey(dt.getAccountId())) {
                amountTransDetailPerAccount.put(dt.getAccountId(), amountTransDetailPerAccount.get(dt.getAccountId()).add(localAmount));
            } else {
                amountTransDetailPerAccount.put(dt.getAccountId(), localAmount);
            }
        }

        Set<Long> accountIds = new HashSet<>();
        accountIds.addAll(debitAccounts);
        accountIds.addAll(creditAccounts);

        for(Long accountId : accountIds) {
            if(amountTransDetailPerAccount.get(accountId).compareTo(amountRequestPerAccount.get(accountId)) != 0) {
                throw new BusinessException(errorMessage("invalid_offsetting_account_amount"));
            }
        }
    }

    @Transactional
    public void updateOffsetStatus(Long cid, String uid, Long transHeaderId) {
        OffsettingAccountHeader offsettingAccountHeader = offsettingHeaderRepo.findByCompanyIdAndTransHeaderId(cid, transHeaderId);
        if(offsettingAccountHeader == null) {
            throw new BusinessException("Offsetting not found");
        }
        offsettingAccountHeader.setOffsetStatus(0);
        offsettingAccountHeader.setUpdateBy(uid);
        offsettingHeaderRepo.save(offsettingAccountHeader);
    }

    @Transactional
    public List<ResultAutoOffsetDTO> autoOffsettingDocument(Long cid, String uid, List<Long> tranIds) {
        List<ResultAutoOffsetDTO> resultAutoOffsetDTOS = new ArrayList<>();

        List<GlTransHeader> glTransHeaders = transHeaderRepo.getForAutoOffset(cid, tranIds, Constants.ENTITY_ACTIVE);
        for (GlTransHeader glTransHeader : glTransHeaders) {
            List<GlTransDetails> glTransDetails = transDetailsRepo
                    .findAllByCompanyIdAndGlTransHeaderIdAndStatus(cid, glTransHeader.getId(), Constants.ENTITY_ACTIVE);
            glTransDetails.forEach(td -> { if (td.getReferenceItemId() == null)
                throw new BusinessException("reference_item_id_not_found");
            });

            List<GlTransDetails> debitDetails = glTransDetails.stream().filter(d -> Objects.equals(d.getRecordType(), Constants.TRANSACTION_RECORD_TYPE_DEBIT)).collect(Collectors.toList());
            List<GlTransDetails> creditDetails = glTransDetails.stream().filter(d -> Objects.equals(d.getRecordType(), Constants.TRANSACTION_RECORD_TYPE_CREDIT)).collect(Collectors.toList());
            String message = validGlTransDetail(debitDetails, creditDetails);

            ResultAutoOffsetDTO resultAutoOffsetDTO = new ResultAutoOffsetDTO();
            resultAutoOffsetDTO.setDocumentTypeId(glTransHeader.getDocumentTypeId());
            resultAutoOffsetDTO.setPostingDate(glTransHeader.getPostingDate());
            resultAutoOffsetDTO.setDocumentNumber(glTransHeader.getDocumentNumber());
            resultAutoOffsetDTO.setCreatedBy(uid);
            resultAutoOffsetDTO.setPeriodId(glTransHeader.getPeriodId());
            resultAutoOffsetDTO.setFiscalYearId(glTransHeader.getFiscalYearId());

            if(ObjectUtils.isEmpty(message)) {
                //success
                message = errorMessage("offsetting-successfully");
                OffsettingAccountHeader offsettingAccountHeader = new OffsettingAccountHeader();
                offsettingAccountHeader.setCompanyId(cid);
                offsettingAccountHeader.setTransHeaderId(glTransHeader.getId());
                offsettingAccountHeader.setOffsetStatus(1);
                offsettingAccountHeader.setCreateBy(uid);
                offsettingAccountHeader.setUpdateBy(uid);
                OffsettingAccountHeader savedOffsetHeader = offsettingHeaderRepo.save(offsettingAccountHeader);

                if (debitDetails.size() == 1 && creditDetails.size() > 1) {
                    //1 debit, n credit
                    offsetAuto(cid, uid, savedOffsetHeader.getId(), glTransHeader.getPostingType(), creditDetails, debitDetails.get(0));
                } else if (creditDetails.size() == 1 && debitDetails.size() > 1) {
                    //n debit, 1 credit
                    offsetAuto(cid, uid, savedOffsetHeader.getId(), glTransHeader.getPostingType(), debitDetails, creditDetails.get(0));
                } else if (debitDetails.size() == 1 && creditDetails.size() == 1) {
                    //1 debit, 1 credit
                    offsetAuto(cid, uid, savedOffsetHeader.getId(), glTransHeader.getPostingType(), debitDetails, creditDetails.get(0));
                }
                resultAutoOffsetDTO.setNote(message);
                resultAutoOffsetDTO.setOffsetStatus(1);

            } else {
                resultAutoOffsetDTO.setNote(message);
                resultAutoOffsetDTO.setOffsetStatus(0);
            }
            resultAutoOffsetDTOS.add(resultAutoOffsetDTO);
        }
        return resultAutoOffsetDTOS;
    }

    private String validGlTransDetail(List<GlTransDetails> debitDetails, List<GlTransDetails> creditDetails) {
        String message = "";
        BigDecimal totalDebit = debitDetails.stream().map(GlTransDetails::getLocalAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalCredit = creditDetails.stream().map(GlTransDetails::getLocalAmount).reduce(BigDecimal.ZERO, BigDecimal::add);

        if (totalDebit.abs().subtract(totalCredit.abs()).compareTo(BigDecimal.ZERO) != 0) {
            message = errorMessage("debit_and_credit_not_equal");
        }

        //n-debit, n-credit
        if (debitDetails.size() > 1 && creditDetails.size() > 1) {
            message = errorMessage("offset_for_multiple_debit_and_credit_is_not_implemented_yet");
        }
        return message;
    }

    private void offsetAuto(Long cid, String uid, Long offsetHeaderId, int postingType,
                            List<GlTransDetails> offset, GlTransDetails isOffset) {
        List<OffsettingAccountItem> offsets = new ArrayList<>();
        for (GlTransDetails detail : offset) {
            OffsettingAccountItem off = new OffsettingAccountItem();
            off.setCompanyId(cid);
            off.setCreateBy(uid);
            off.setUpdateBy(uid);
            off.setLocalAmount(detail.getLocalAmount().abs());
            off.setTransactionAmount(detail.getTransactionAmount().abs());
            off.setOffsetHeaderId(offsetHeaderId);
            off.setPostingType(postingType);
            if (Objects.equals(isOffset.getRecordType(), Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                off.setDebitAcct(isOffset.getAccountId());
                off.setCreditAcct(detail.getAccountId());
                off.setReferenceCreditId(detail.getReferenceItemId());
                off.setReferenceDebitId(isOffset.getReferenceItemId());
            } else {
                off.setDebitAcct(detail.getAccountId());
                off.setCreditAcct(isOffset.getAccountId());
                off.setReferenceCreditId(isOffset.getReferenceItemId());
                off.setReferenceDebitId(detail.getReferenceItemId());
            }
            offsets.add(off);
        }
        offsettingItemRepo.saveAll(offsets);
    }

    public List<DetailAccountDTO> getListByListTransHeaderId(Long cid, List<Long> listTransHeaderId) {
        return offsettingItemRepo.getListForGLGeneralLedger(cid,listTransHeaderId);
    }

}