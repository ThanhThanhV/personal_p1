package com.xdp.erp.accounting.service;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.dto.DocumentOffsettingDTO;
import com.xdp.erp.accounting.dto.OffsettingAccountItemDTO;
import com.xdp.erp.accounting.dto.ResultAutoOffsetDTO;
import com.xdp.erp.accounting.dto.reportDetailAccount.DetailAccountDTO;
import com.xdp.erp.accounting.job.service.OffsettingAccountHistoryJobService;
import com.xdp.erp.accounting.model.GlTransDetails;
import com.xdp.erp.accounting.model.GlTransHeader;
import com.xdp.erp.accounting.model.OffsettingAccountHeader;
import com.xdp.erp.accounting.model.OffsettingAccountItem;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.accounting.request.OffsettingAccountItemRequest;
import com.xdp.erp.accounting.request.OffsettingDocumentRequest;
import com.xdp.erp.accounting.share.dto.GlTransDetailsDTO;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

import static com.xdp.erp.accounting.utils.ErrorUtil.errorMessage;

@Slf4j
@Service
public class OffsettingAccountService {
    private final GlTransHeaderRepo transHeaderRepo;

    private final GlTransDetailsRepo transDetailsRepo;

    private final OffsettingHeaderRepo offsettingHeaderRepo;

    private final OffsettingItemRepo offsettingItemRepo;

    private final ErpMdModuleService mdModuleService;

    private final ObjectMapper objectMapper;

    private final ArTransHeaderRepo arTransHeaderRepo;

    private final ApTransHeaderRepo apTransHeaderRepo;

    private final OffsettingAccountHistoryJobService historyJobService;

    public OffsettingAccountService(GlTransHeaderRepo transHeaderRepo, GlTransDetailsRepo transDetailsRepo, OffsettingHeaderRepo offsettingHeaderRepo, OffsettingItemRepo offsettingItemRepo, ErpMdModuleService mdModuleService, ObjectMapper objectMapper, ArTransHeaderRepo arTransHeaderRepo, ApTransHeaderRepo apTransHeaderRepo, OffsettingAccountHistoryJobService historyJobService) {
        this.transHeaderRepo = transHeaderRepo;
        this.transDetailsRepo = transDetailsRepo;
        this.offsettingHeaderRepo = offsettingHeaderRepo;
        this.offsettingItemRepo = offsettingItemRepo;
        this.mdModuleService = mdModuleService;
        this.objectMapper = objectMapper;
        this.arTransHeaderRepo = arTransHeaderRepo;
        this.apTransHeaderRepo = apTransHeaderRepo;
        this.historyJobService = historyJobService;
    }

    public Page<DocumentOffsettingDTO> getDocumentOffsetting(Long cid, String uid, String key,
                                                             Instant fromDate, Instant toDate,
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
                        documentTypeIdsToQuery, createdBy, offsetStatus, pageable);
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
        if (documentOffsettingDTO == null) {
            throw new BusinessException(Constants.ValidationCode.offsetting_not_found);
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
                .findAllByCompanyIdAndGlTransHeaderIdAndStatusOrderByDescriptionAscRecordTypeAsc(cid, documentOffsettingDTO.getTransHeaderId(), Constants.ENTITY_ACTIVE);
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
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.transaction_header_not_found));

        if (offsettingHeaderRepo.existByTransHeaderIdAndOffsetStatus(offsettingRequest.getTransHeaderId(), 1)) {
            throw new BusinessException(Constants.ValidationCode.offsetting_already_existed);
        }
        List<GlTransDetails> transDetailsDTOList = transDetailsRepo
                .findAllByCompanyIdAndGlTransHeaderIdAndStatusOrderByDescriptionAscRecordTypeAsc(cid, glTransHeader.getId(), Constants.ENTITY_ACTIVE);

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
            if (!creditAccounts.contains(o.getCreditAcct()) || !debitAccounts.contains(o.getDebitAcct())) {
                throw new BusinessException(Constants.ValidationCode.invalid_offsetting_account);
            }
        });
        if (glTransHeader.getPostingType() == null) {
            throw new BusinessException(Constants.ValidationCode.invalid_posting_type);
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
            // Map các trường mới (luồng history) - không thay đổi logic cũ ở trên
            offsettingAccountItem.setFiscalYearId(glTransHeader.getFiscalYearId());
            offsettingAccountItem.setPeriodId(glTransHeader.getPeriodId());
            offsettingAccountItem.setPostingDate(glTransHeader.getPostingDate());
            resolvePartnerInfo(cid, glTransHeader, offsettingAccountItem);
            offsettingItemRepo.save(offsettingAccountItem);
        }
        // Realtime sync → OffsettingAccountHistory
        triggerHistorySync(cid, uid, glTransHeader);
        return null;
    }

    private void validateTotalAmount(List<GlTransDetails> transDetailsDTOList,
                                     List<OffsettingAccountItemRequest> offsettingAccountItems,
                                     int postingType) {
        BigDecimal totalDebit = transDetailsDTOList.stream()
                .filter(glTransDetails -> glTransDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT))
                .map(GlTransDetails::getLocalAmount)
                .map(BigDecimal::abs)
                .reduce(BigDecimal.ZERO, BigDecimal::add);


        BigDecimal totalDebitRequest = BigDecimal.ZERO;
        for (OffsettingAccountItemRequest itemRequest : offsettingAccountItems) {
            totalDebitRequest = totalDebitRequest.add(itemRequest.getLocalAmount());
        }
        int localAmountScale = Math.max(totalDebit.scale(), totalDebitRequest.scale());
        if (totalDebitRequest.setScale(localAmountScale, java.math.RoundingMode.HALF_UP)
                .compareTo(totalDebit.setScale(localAmountScale, java.math.RoundingMode.HALF_UP)) != 0) {
            throw new BusinessException(Constants.ValidationCode.invalid_offsetting_total_local_amount);
        }

        BigDecimal totalTransAmount = transDetailsDTOList.stream()
                .filter(glTransDetails -> glTransDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT))
                .map(GlTransDetails::getTransactionAmount)
                .map(BigDecimal::abs)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalTransAmountRequest = BigDecimal.ZERO;
        for (OffsettingAccountItemRequest itemRequest : offsettingAccountItems) {
            totalTransAmountRequest = totalTransAmountRequest.add(itemRequest.getTransactionAmount());
        }
        int transAmountScale = Math.max(totalTransAmount.scale(), totalTransAmountRequest.scale());
        if (totalTransAmount.setScale(transAmountScale, java.math.RoundingMode.HALF_UP)
                .compareTo(totalTransAmountRequest.setScale(transAmountScale, java.math.RoundingMode.HALF_UP)) != 0) {
            throw new BusinessException(Constants.ValidationCode.invalid_offsetting_total_transaction_amount);
        }
    }

    private void validateAmountPerAccount(List<GlTransDetails> transDetailsDTOList, List<Long> creditAccounts,
                                          List<Long> debitAccounts,
                                          List<OffsettingAccountItemRequest> offsettingAccountItems,
                                          int postingType) {
        Map<Long, BigDecimal> amountRequestPerAccount = new HashMap<>();

        for (OffsettingAccountItemRequest itemRequest : offsettingAccountItems) {
            //tk no
            if (amountRequestPerAccount.containsKey(itemRequest.getDebitAcct())) {
                amountRequestPerAccount.put(itemRequest.getDebitAcct(), amountRequestPerAccount.get(itemRequest.getDebitAcct()).add(itemRequest.getLocalAmount()));
            } else {
                amountRequestPerAccount.put(itemRequest.getDebitAcct(), itemRequest.getLocalAmount());
            }
            //tk co
            if (amountRequestPerAccount.containsKey(itemRequest.getCreditAcct())) {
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

            if (amountTransDetailPerAccount.containsKey(dt.getAccountId())) {
                amountTransDetailPerAccount.put(dt.getAccountId(), amountTransDetailPerAccount.get(dt.getAccountId()).add(localAmount));
            } else {
                amountTransDetailPerAccount.put(dt.getAccountId(), localAmount);
            }
        }

        Set<Long> accountIds = new HashSet<>();
        accountIds.addAll(debitAccounts);
        accountIds.addAll(creditAccounts);

        for (Long accountId : accountIds) {
            if (amountTransDetailPerAccount.get(accountId).compareTo(amountRequestPerAccount.get(accountId)) != 0) {
                throw new BusinessException(Constants.ValidationCode.invalid_offsetting_account_amount);
            }
        }
    }

    @Transactional
    public void updateOffsetStatus(Long cid, String uid, Long transHeaderId) {
        OffsettingAccountHeader offsettingAccountHeader = offsettingHeaderRepo.findByCompanyIdAndTransHeaderId(cid, transHeaderId);
        if (offsettingAccountHeader == null) {
            throw new BusinessException(Constants.ValidationCode.offsetting_not_found);
        }
        // Chỉ rollback khi đang chuyển từ 1 → 0 (guard double-rollback)
        boolean wasOffset = Integer.valueOf(1).equals(offsettingAccountHeader.getOffsetStatus());
        offsettingAccountHeader.setOffsetStatus(0);
        offsettingAccountHeader.setUpdateBy(uid);
        offsettingHeaderRepo.save(offsettingAccountHeader);

        if (wasOffset) {
            historyJobService.rollbackHistoryForTransHeader(cid, uid, transHeaderId);
        }
    }

//    @Transactional(noRollbackFor = BusinessException.class)
    @Transactional
    public List<ResultAutoOffsetDTO> checkAndCreateOffsettingDocument(Long cid, String uid, List<Long> tranId) {
        List<ResultAutoOffsetDTO> resultAutoOffsetDTOS = new ArrayList<>();

        List<GlTransHeader> glTransHeaders = transHeaderRepo.getForAutoOffset(cid, tranId, Constants.ENTITY_ACTIVE);
        for (GlTransHeader glTransHeader : glTransHeaders) {
            List<GlTransDetails> glTransDetails = transDetailsRepo
                    .findAllByCompanyIdAndGlTransHeaderIdAndStatusOrderByDescriptionAscRecordTypeAsc(cid, glTransHeader.getId(), Constants.ENTITY_ACTIVE);
            glTransDetails.forEach(td -> {
                if (td.getReferenceItemId() == null)
                    throw new BusinessException(Constants.ValidationCode.reference_item_id_not_found);
            });

            // Ngoại bảng hay không được xác định 1 LẦN cho CẢ header qua GlTransHeader.funcType (không
            // suy theo size của từng nhóm referenceItemId bên dưới) — vì mỗi dòng GL module tự sinh
            // referenceItemId riêng theo id của chính nó khi request không truyền referenceItemId
            // (xem GlTransHeaderService#createTransDetail), nên 1 group referenceItemId chỉ có 1 dòng
            // hoàn toàn có thể là dòng của 1 voucher N-N bình thường (TK thường), không phải ngoại bảng.
            boolean headerIsOffBalance = isOffBalanceTransaction(glTransHeader);

            OffsettingAccountHeader offsettingAccountHeader = new OffsettingAccountHeader();
            offsettingAccountHeader.setCompanyId(cid);
            offsettingAccountHeader.setTransHeaderId(glTransHeader.getId());
            offsettingAccountHeader.setOffsetStatus(1);
            offsettingAccountHeader.setCreateBy(uid);
            offsettingAccountHeader.setUpdateBy(uid);
            OffsettingAccountHeader savedOffsetHeader = offsettingHeaderRepo.save(offsettingAccountHeader);

            try {
                ResultAutoOffsetDTO resultAutoOffsetDTO = new ResultAutoOffsetDTO();
                resultAutoOffsetDTO.setDocumentTypeId(glTransHeader.getDocumentTypeId());
                resultAutoOffsetDTO.setPostingDate(glTransHeader.getPostingDate());
                resultAutoOffsetDTO.setDocumentNumber(glTransHeader.getDocumentNumber());
                resultAutoOffsetDTO.setCreatedBy(uid);
                resultAutoOffsetDTO.setPeriodId(glTransHeader.getPeriodId());
                resultAutoOffsetDTO.setFiscalYearId(glTransHeader.getFiscalYearId());
                List<OffsettingAccountItem> allItems = new ArrayList<>();

                if (headerIsOffBalance) {
                    // Bút toán ngoại bảng: KHÔNG ghép cặp theo referenceItemId (mỗi dòng độc lập, có
                    // thể trùng referenceItemId hay không cũng không quan trọng) — build thẳng 1
                    // OffsettingAccountItem/dòng cho TOÀN BỘ glTransDetails, vế còn lại để null.
                    for (GlTransDetails d : glTransDetails) {
                        allItems.add(buildOffBalanceOffsetItem(cid, uid, savedOffsetHeader.getId(), glTransHeader, d));
                    }
                } else {
                    Map<Long, List<GlTransDetails>> groupByReferenceItemId = glTransDetails.stream()
                            .collect(Collectors.groupingBy(GlTransDetails::getReferenceItemId));
                    for (Map.Entry<Long, List<GlTransDetails>> entry : groupByReferenceItemId.entrySet()) {
                        Long referenceItemId = entry.getKey();
                        List<GlTransDetails> details = entry.getValue();
                        List<GlTransDetails> debitDetails = details.stream().filter(d -> Objects.equals(d.getRecordType(), Constants.TRANSACTION_RECORD_TYPE_DEBIT)).toList();
                        List<GlTransDetails> creditDetails = details.stream().filter(d -> Objects.equals(d.getRecordType(), Constants.TRANSACTION_RECORD_TYPE_CREDIT)).toList();

                        if (debitDetails.size() + creditDetails.size() == 1) {
                            // Group referenceItemId chỉ có 1 dòng nhưng header KHÔNG phải ngoại bảng
                            // (TK thường) — dòng này không có vế đối ứng trong CÙNG group
                            // (referenceItemId không được gán để ghép cặp). Không tự suy đại 1 vế
                            // ngoại bảng giả — throw để offsetting fail rõ ràng (offsetStatus=0),
                            // tránh sinh sai dữ liệu TK đối ứng.
                            log.warn("[OFFSET_AUTO] singleton referenceItemId group on a non off-balance header: referenceItemId={}, glTransHeaderId={}",
                                    referenceItemId, glTransHeader.getId());
                            throw new BusinessException(Constants.ValidationCode.offset_for_multiple_debit_and_credit_is_not_implemented_yet);
                        } else if (debitDetails.size() == 1 && creditDetails.size() == 1) {
                            String message = validGlTransDetail(debitDetails, creditDetails);
                            if (!ObjectUtils.isEmpty(message)) throw new BusinessException(errorMessage(message));
                            allItems.addAll(buildOffsetItems(cid, uid, savedOffsetHeader.getId(), glTransHeader, debitDetails, creditDetails.getFirst()));
                        } else if (debitDetails.size() == 1 && creditDetails.size() > 1) {
                            String message = validGlTransDetail(debitDetails, creditDetails);
                            if (!ObjectUtils.isEmpty(message)) throw new BusinessException(errorMessage(message));
                            allItems.addAll(buildOffsetItems(cid, uid, savedOffsetHeader.getId(), glTransHeader, creditDetails, debitDetails.getFirst()));
                        } else if (creditDetails.size() == 1 && debitDetails.size() > 1) {
                            String message = validGlTransDetail(debitDetails, creditDetails);
                            if (!ObjectUtils.isEmpty(message)) throw new BusinessException(errorMessage(message));
                            allItems.addAll(buildOffsetItems(cid, uid, savedOffsetHeader.getId(), glTransHeader, debitDetails, creditDetails.getFirst()));
                        } else if (debitDetails.size() == creditDetails.size()) {
                            // N-N: match chéo theo abs(localAmount)
                            List<GlTransDetails> unmatchedCredits = new ArrayList<>(creditDetails);
                            for (GlTransDetails debit : debitDetails) {
                                BigDecimal debitAmt = debit.getLocalAmount() != null ? debit.getLocalAmount().abs() : BigDecimal.ZERO;
                                GlTransDetails matched = unmatchedCredits.stream()
                                        .filter(c -> debitAmt.compareTo(c.getLocalAmount() != null ? c.getLocalAmount().abs() : BigDecimal.ZERO) == 0)
                                        .findFirst().orElse(null);
                                if (matched == null) {
                                    log.warn("[OFFSET_AUTO] N-N no matching credit for debit: referenceItemId={}, glTransHeaderId={}, debitId={}, amount={}",
                                            referenceItemId, glTransHeader.getId(), debit.getId(), debitAmt);
                                    throw new BusinessException(Constants.ValidationCode.debit_and_credit_not_equal);
                                }
                                unmatchedCredits.remove(matched);
                                allItems.addAll(buildOffsetItems(cid, uid, savedOffsetHeader.getId(), glTransHeader, List.of(debit), matched));
                            }
                        } else {
                            log.warn("[OFFSET_AUTO] N-debit + M-credit not supported: referenceItemId={}, glTransHeaderId={}, debitCount={}, creditCount={}",
                                    referenceItemId, glTransHeader.getId(), debitDetails.size(), creditDetails.size());
                            throw new BusinessException(Constants.ValidationCode.offset_for_multiple_debit_and_credit_is_not_implemented_yet);
                        }
                    }
                }
                // 1 lần save + 1 lần history cho toàn bộ header
                offsettingItemRepo.saveAll(allItems);
                triggerHistorySync(cid, uid, glTransHeader);
                resultAutoOffsetDTOS.add(resultAutoOffsetDTO);
            } catch (BusinessException e) {
                savedOffsetHeader.setOffsetStatus(0);
                offsettingHeaderRepo.save(savedOffsetHeader);
            }
        }
        return resultAutoOffsetDTOS;
    }


    @Transactional
    public List<ResultAutoOffsetDTO> autoOffsettingDocument(Long cid, String uid, List<Long> tranIds) {
        List<ResultAutoOffsetDTO> resultAutoOffsetDTOS = new ArrayList<>();

        List<GlTransHeader> glTransHeaders = transHeaderRepo.getForAutoOffset(cid, tranIds, Constants.ENTITY_ACTIVE);
        for (GlTransHeader glTransHeader : glTransHeaders) {
            List<GlTransDetails> glTransDetails = transDetailsRepo
                    .findAllByCompanyIdAndGlTransHeaderIdAndStatusOrderByDescriptionAscRecordTypeAsc(cid, glTransHeader.getId(), Constants.ENTITY_ACTIVE);
            glTransDetails.forEach(td -> {
                if (td.getReferenceItemId() == null)
                    throw new BusinessException(Constants.ValidationCode.reference_item_id_not_found);
            });

            List<GlTransDetails> debitDetails = glTransDetails.stream().filter(d -> Objects.equals(d.getRecordType(), Constants.TRANSACTION_RECORD_TYPE_DEBIT)).collect(Collectors.toList());
            List<GlTransDetails> creditDetails = glTransDetails.stream().filter(d -> Objects.equals(d.getRecordType(), Constants.TRANSACTION_RECORD_TYPE_CREDIT)).collect(Collectors.toList());
            // Bút toán ngoại bảng: 1..N dòng (mỗi dòng chỉ Nợ hoặc Có), không có vế đối ứng thật — bỏ
            // qua validGlTransDetail (luôn báo lệch vì không cần cân Nợ/Có), xử lý riêng ở nhánh
            // isOffBalance bên dưới. Xác định qua GlTransHeader.funcType — KHÔNG suy theo số dòng.
            boolean isOffBalance = isOffBalanceTransaction(glTransHeader);
            String message = isOffBalance ? "" : validGlTransDetail(debitDetails, creditDetails);

            ResultAutoOffsetDTO resultAutoOffsetDTO = new ResultAutoOffsetDTO();
            resultAutoOffsetDTO.setDocumentTypeId(glTransHeader.getDocumentTypeId());
            resultAutoOffsetDTO.setPostingDate(glTransHeader.getPostingDate());
            resultAutoOffsetDTO.setDocumentNumber(glTransHeader.getDocumentNumber());
            resultAutoOffsetDTO.setCreatedBy(uid);
            resultAutoOffsetDTO.setPeriodId(glTransHeader.getPeriodId());
            resultAutoOffsetDTO.setFiscalYearId(glTransHeader.getFiscalYearId());

            if (ObjectUtils.isEmpty(message)) {
                //success
                message = errorMessage("offsetting-successfully");
                OffsettingAccountHeader offsettingAccountHeader = new OffsettingAccountHeader();
                offsettingAccountHeader.setCompanyId(cid);
                offsettingAccountHeader.setTransHeaderId(glTransHeader.getId());
                offsettingAccountHeader.setOffsetStatus(1);
                offsettingAccountHeader.setCreateBy(uid);
                offsettingAccountHeader.setUpdateBy(uid);
                OffsettingAccountHeader savedOffsetHeader = offsettingHeaderRepo.save(offsettingAccountHeader);

                List<OffsettingAccountItem> allItems = new ArrayList<>();
                if (isOffBalance) {
                    // Bút toán ngoại bảng: mỗi dòng (Nợ hoặc Có) độc lập, không có vế đối ứng thật —
                    // lưu thẳng 1 OffsettingAccountItem/dòng, vế còn lại để null.
                    for (GlTransDetails d : glTransDetails) {
                        allItems.add(buildOffBalanceOffsetItem(cid, uid, savedOffsetHeader.getId(), glTransHeader, d));
                    }
                } else if (debitDetails.size() == 1 && creditDetails.size() > 1) {
                    allItems.addAll(buildOffsetItems(cid, uid, savedOffsetHeader.getId(), glTransHeader, creditDetails, debitDetails.get(0)));
                } else if (creditDetails.size() == 1 && debitDetails.size() > 1) {
                    allItems.addAll(buildOffsetItems(cid, uid, savedOffsetHeader.getId(), glTransHeader, debitDetails, creditDetails.get(0)));
                } else if (debitDetails.size() == 1 && creditDetails.size() == 1) {
                    allItems.addAll(buildOffsetItems(cid, uid, savedOffsetHeader.getId(), glTransHeader, debitDetails, creditDetails.get(0)));
                }
                offsettingItemRepo.saveAll(allItems);
                triggerHistorySync(cid, uid, glTransHeader);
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

    /**
     * Xác định 1 chứng từ có phải bút toán ngoại bảng hay không. Nguồn xác định DUY NHẤT:
     * GlTransHeader.funcType = off_balance (client/FE tự gửi thẳng khi tạo/sửa chứng từ, xem
     * Constants.FUNC_TYPE) — KHÔNG suy theo số dòng/số vế Nợ-Có hay account.nonReport, để không phụ
     * thuộc I/O tra account và tránh nhầm với voucher N-N thường tình cờ trùng số dòng. Dùng để chọn
     * nhánh build 1 OffsettingAccountItem/dòng (không cần vế đối ứng) thay vì ghép cặp Nợ/Có bình thường.
     */
    private boolean isOffBalanceTransaction(GlTransHeader glTransHeader) {
        return glTransHeader != null && Constants.FUNC_TYPE.off_balance.v().equals(glTransHeader.getFuncType());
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

    private List<OffsettingAccountItem> buildOffsetItems(Long cid, String uid, Long offsetHeaderId, GlTransHeader glTransHeader,
                                                         List<GlTransDetails> offset, GlTransDetails isOffset) {
        List<OffsettingAccountItem> offsets = new ArrayList<>();
        for (GlTransDetails detail : offset) {
            OffsettingAccountItem off = new OffsettingAccountItem();
            off.setCompanyId(cid);
            off.setCreateBy(uid);
            off.setUpdateBy(uid);
            off.setLocalAmount(Optional.ofNullable(detail.getLocalAmount()).map(BigDecimal::abs).orElse(BigDecimal.ZERO));
            off.setTransactionAmount(Optional.ofNullable(detail.getTransactionAmount()).map(BigDecimal::abs).orElse(BigDecimal.ZERO));
            off.setOffsetHeaderId(offsetHeaderId);
            off.setPostingType(glTransHeader.getPostingType());
            if (Objects.equals(isOffset.getRecordType(), Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                off.setDebitAcct(isOffset.getAccountId());
                off.setCreditAcct(detail.getAccountId());
                off.setReferenceCreditId(detail.getId());
                off.setReferenceDebitId(isOffset.getId());
            } else {
                off.setDebitAcct(detail.getAccountId());
                off.setCreditAcct(isOffset.getAccountId());
                off.setReferenceCreditId(isOffset.getId());
                off.setReferenceDebitId(detail.getId());
            }
            off.setFiscalYearId(glTransHeader.getFiscalYearId());
            off.setPeriodId(glTransHeader.getPeriodId());
            off.setPostingDate(glTransHeader.getPostingDate());
            resolvePartnerInfo(cid, glTransHeader, off);
            offsets.add(off);
        }
        return offsets;
    }

    /**
     * Bút toán ngoại bảng: dựng OffsettingAccountItem CHỈ TỪ 1 GlTransDetails (Nợ hoặc Có), không có
     * vế đối ứng thật để match — vế còn lại (debitAcct/creditAcct, referenceDebitId/referenceCreditId
     * tương ứng) để null. Khác buildOffsetItems() (luôn cần 2 vế thật để ghép cặp).
     */
    private OffsettingAccountItem buildOffBalanceOffsetItem(Long cid, String uid, Long offsetHeaderId,
                                                             GlTransHeader glTransHeader, GlTransDetails sole) {
        OffsettingAccountItem off = new OffsettingAccountItem();
        off.setCompanyId(cid);
        off.setCreateBy(uid);
        off.setUpdateBy(uid);
        off.setOffsetHeaderId(offsetHeaderId);
        off.setLocalAmount(Optional.ofNullable(sole.getLocalAmount()).map(BigDecimal::abs).orElse(BigDecimal.ZERO));
        off.setTransactionAmount(Optional.ofNullable(sole.getTransactionAmount()).map(BigDecimal::abs).orElse(BigDecimal.ZERO));
        off.setPostingType(glTransHeader.getPostingType());
        if (Objects.equals(sole.getRecordType(), Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
            off.setDebitAcct(sole.getAccountId());
            off.setReferenceDebitId(sole.getId());
        } else {
            off.setCreditAcct(sole.getAccountId());
            off.setReferenceCreditId(sole.getId());
        }
        off.setFiscalYearId(glTransHeader.getFiscalYearId());
        off.setPeriodId(glTransHeader.getPeriodId());
        off.setPostingDate(glTransHeader.getPostingDate());
        resolvePartnerInfo(cid, glTransHeader, off);
        return off;
    }

    /**
     * Sau khi lưu OffsettingAccountItem, cập nhật ngay OffsettingAccountHistory cho kỳ tương ứng.
     * Bỏ qua nếu periodId hoặc fiscalYearId chưa có — history sẽ được tính qua job backfill sau.
     * Lỗi không làm rollback luồng chính (try/catch bên trong computeAndSaveHistory).
     */
    private void triggerHistorySync(Long cid, String uid, GlTransHeader gl) {
        if (gl.getPeriodId() != null && gl.getFiscalYearId() != null) {
            historyJobService.computeAndSaveHistory(cid, uid, gl.getPeriodId(), gl.getFiscalYearId(), gl.getId());
        }
    }

    private void resolvePartnerInfo(Long cid, GlTransHeader gl, OffsettingAccountItem item) {
        if (Long.valueOf(5L).equals(gl.getModuleId())) {
            arTransHeaderRepo.findByCompanyIdAndDocumentNumberAndStatus(cid, gl.getDocumentNumber(), Constants.ENTITY_ACTIVE)
                    .ifPresent(ar -> {
                        item.setPartnerType("CUSTOMER");
                        item.setPartnerId(ar.getCustomerId());
                    });
        } else if (Long.valueOf(2L).equals(gl.getModuleId())) {
            apTransHeaderRepo.findByCompanyIdAndDocumentNumberAndStatus(cid, gl.getDocumentNumber(), Constants.ENTITY_ACTIVE)
                    .ifPresent(ap -> {
                        item.setPartnerType("VENDOR");
                        item.setPartnerId(ap.getVendorId());
                    });
        }
    }

    public List<DetailAccountDTO> getListByListTransHeaderId(Long cid, List<Long> listTransHeaderId) {
        return offsettingItemRepo.getListForGLGeneralLedger(cid, listTransHeaderId);
    }

}
