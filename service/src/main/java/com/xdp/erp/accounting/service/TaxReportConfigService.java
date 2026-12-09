package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.Report.TaxConfigFormulaDTO;
import com.xdp.erp.accounting.dto.Report.TaxConfigFormulaLineDTO;
import com.xdp.erp.accounting.dto.Report.TaxConfigItemDTO;
import com.xdp.erp.accounting.dto.request.TaxConfigDTO;
import com.xdp.erp.accounting.model.TaxReportConfig;
import com.xdp.erp.accounting.model.TaxReportFormula;
import com.xdp.erp.accounting.model.TaxReportFormulaLine;
import com.xdp.erp.accounting.model.TaxReportItem;
import com.xdp.erp.accounting.repo.TaxReportConfigRepo;
import com.xdp.erp.accounting.repo.TaxReportFormulaLineRepo;
import com.xdp.erp.accounting.repo.TaxReportFormulaRepo;
import com.xdp.erp.accounting.repo.TaxReportItemRepo;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import lombok.RequiredArgsConstructor;

import static com.xdp.erp.accounting.utils.ErrorUtil.errorMessage;
import org.apache.commons.collections.CollectionUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.ObjectUtils;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TaxReportConfigService {
    private static final String TONG_HOP = "TONGHOP";
    private static final String CHI_TIET = "CHITIET";
    private final TaxReportConfigRepo taxReportConfigRepo;
    private final TaxReportItemRepo taxReportItemRepo;
    private final TaxReportFormulaRepo taxReportFormulaRepo;
    private final TaxReportFormulaLineRepo taxReportFormulaLineRepo;

    @Transactional
    public void saveConfig(Long cid, String uid, TaxConfigDTO request) {
        String reportCode = request.getReportCode();

        validate(request.getItems());

        // Upsert bảng cha TaxReportConfig
        TaxReportConfig config = taxReportConfigRepo.findByReportCodeAndCompanyId(reportCode, cid)
                .orElseGet(() -> TaxReportConfig.builder()
                        .reportCode(reportCode)
                        .createBy(uid)
                        .build());
        config.setCompanyId(cid);
        config.setCreateBy(uid);
        config.setReportName(request.getReportName());
        config.setReportType(request.getReportType());
        config.setUpdateBy(uid);
        taxReportConfigRepo.save(config);

        // Xóa toàn bộ dữ liệu cũ (child trước, parent sau)
        taxReportFormulaLineRepo.deleteByReportCodeAndCompanyId(reportCode, cid);
        taxReportFormulaRepo.deleteByReportCodeAndCompanyId(reportCode, cid);
        taxReportItemRepo.deleteByReportCodeAndCompanyId(reportCode, cid);

        if (CollectionUtils.isEmpty(request.getItems())) return;

        for (TaxConfigItemDTO itemDTO : request.getItems()) {
            TaxReportItem item = TaxReportItem.builder()
                    .reportCode(reportCode)
                    .itemCode(itemDTO.getItemCode() != null && !itemDTO.getItemCode().isBlank()
                            ? itemDTO.getItemCode().trim() : null)
                    .itemName(itemDTO.getItemName() != null ? itemDTO.getItemName().trim() : null)
                    .itemType(itemDTO.getItemType())
                    .sortOrder(itemDTO.getSortOrder())
                    .bold(itemDTO.getBold())
                    .italic(itemDTO.getItalic())
                    .hidden(itemDTO.getHidden())
                    .formulaModified(itemDTO.getFormulaModified())
                    .disclosure(itemDTO.getDisclosure())
                    .tabCode(itemDTO.getTabCode())
                    .content(itemDTO.getContent())
                    .createBy(uid)
                    .companyId(cid)
                    .updateBy(uid)
                    .build();
            taxReportItemRepo.save(item);

            if (CollectionUtils.isEmpty(itemDTO.getFormulas())) continue;

            for (TaxConfigFormulaDTO formulaDTO : itemDTO.getFormulas()) {
                TaxReportFormula formula = TaxReportFormula.builder()
                        .reportCode(reportCode)
                        .itemId(item.getId())
                        .columnType(formulaDTO.getColumnType())
                        .formulaText(formulaDTO.getFormulaText())
                        .createBy(uid)
                        .companyId(cid)
                        .updateBy(uid)
                        .build();
                taxReportFormulaRepo.save(formula);

                if (CollectionUtils.isEmpty(formulaDTO.getLines())) continue;

                List<TaxReportFormulaLine> lines = formulaDTO.getLines().stream()
                        .map(lineDTO -> TaxReportFormulaLine.builder()
                                .reportCode(reportCode)
                                .formulaId(formula.getId())
                                .sortOrder(lineDTO.getSortOrder())
                                .operation(lineDTO.getOperation() != null ? lineDTO.getOperation().trim() : null)
                                .refItemCode(lineDTO.getRefItemCode() != null ? lineDTO.getRefItemCode().trim() : null)
                                .formulaSymbol(lineDTO.getFormulaSymbol() != null ? lineDTO.getFormulaSymbol().trim() : null)
                                .description(lineDTO.getDescription())
                                .accountCodes(lineDTO.getAccountCodes())
                                .offsetAccountCodes(lineDTO.getOffsetAccountCodes())
                                .transactionTypeIds(lineDTO.getTransactionTypeIds())
                                .customerIds(lineDTO.getCustomerIds())
                                .vendorIds(lineDTO.getVendorIds())
                                .companyId(cid)
                                .createBy(uid)
                                .updateBy(uid)
                                .build())
                        .collect(Collectors.toList());
                taxReportFormulaLineRepo.saveAll(lines);
            }
        }
    }

    public List<TaxConfigDTO> listAll(Long cid) {
        return taxReportConfigRepo.findAllByCompanyIdAndStatusOrderByReportCodeAsc(cid, Constants.ENTITY_ACTIVE)
                .stream()
                .map(c -> TaxConfigDTO.builder()
                        .reportCode(c.getReportCode())
                        .reportName(c.getReportName())
                        .reportType(c.getReportType())
                        .build())
                .collect(Collectors.toList());
    }

    public TaxConfigDTO getByReportCode(Long cid, String uid, String reportCode) {
        TaxReportConfig config = taxReportConfigRepo.findByReportCodeAndCompanyId(reportCode, cid).orElse(null);

        List<TaxReportItem> items = taxReportItemRepo
                .findByReportCodeAndCompanyIdOrderBySortOrderAsc(reportCode, cid);
        List<TaxReportFormula> formulas = taxReportFormulaRepo
                .findByReportCodeAndCompanyId(reportCode, cid);
        List<TaxReportFormulaLine> lines = taxReportFormulaLineRepo
                .findByReportCodeAndCompanyIdOrderBySortOrderAsc(reportCode, cid);

        Map<Long, List<TaxReportFormula>> formulaByItemId = formulas.stream()
                .collect(Collectors.groupingBy(TaxReportFormula::getItemId));
        Map<Long, List<TaxReportFormulaLine>> lineByFormulaId = lines.stream()
                .collect(Collectors.groupingBy(TaxReportFormulaLine::getFormulaId));

        List<TaxConfigItemDTO> itemDTOs = items.stream()
                .map(item -> {
                    List<TaxConfigFormulaDTO> formulaDTOs = formulaByItemId
                            .getOrDefault(item.getId(), Collections.emptyList())
                            .stream()
                            .map(formula -> {
                                List<TaxConfigFormulaLineDTO> lineDTOs = lineByFormulaId
                                        .getOrDefault(formula.getId(), Collections.emptyList())
                                        .stream()
                                        .map(line -> TaxConfigFormulaLineDTO.builder()
                                                .id(line.getId())
                                                .operation(line.getOperation())
                                                .sortOrder(line.getSortOrder())
                                                .refItemCode(line.getRefItemCode())
                                                .formulaSymbol(line.getFormulaSymbol())
                                                .description(line.getDescription())
                                                .accountCodes(line.getAccountCodes())
                                                .offsetAccountCodes(line.getOffsetAccountCodes())
                                                .transactionTypeIds(line.getTransactionTypeIds())
                                                .customerIds(line.getCustomerIds())
                                                .vendorIds(line.getVendorIds())
                                                .build())
                                        .collect(Collectors.toList());
                                return TaxConfigFormulaDTO.builder()
                                        .id(formula.getId())
                                        .columnType(formula.getColumnType())
                                        .formulaText(formula.getFormulaText())
                                        .lines(lineDTOs)
                                        .build();
                            })
                            .collect(Collectors.toList());
                    return TaxConfigItemDTO.builder()
                            .id(item.getId())
                            .itemCode(item.getItemCode())
                            .itemName(item.getItemName())
                            .itemType(item.getItemType())
                            .sortOrder(item.getSortOrder())
                            .bold(item.getBold())
                            .italic(item.getItalic())
                            .hidden(item.getHidden())
                            .formulaModified(item.getFormulaModified())
                            .disclosure(item.getDisclosure())
                            .tabCode(item.getTabCode())
                            .content(item.getContent())
                            .formulas(formulaDTOs)
                            .build();
                })
                .collect(Collectors.toList());

        return TaxConfigDTO.builder()
                .reportCode(reportCode)
                .reportName(config != null ? config.getReportName() : null)
                .reportType(config != null ? config.getReportType() : null)
                .items(itemDTOs)
                .build();
    }

    private void validate(List<TaxConfigItemDTO> items) {
        if (CollectionUtils.isEmpty(items)) return;

        // Map lưu vết các mã chỉ tiêu đã xuất hiện theo từng tabCode
        Map<String, Set<String>> tabToSeenCodes = new HashMap<>();

        for (TaxConfigItemDTO item : items) {
            // itemName bắt buộc (thay itemCode)
            if (item.getItemName() == null || item.getItemName().isBlank())
                throw new BusinessException(Constants.ValidationCode.item_name_is_required);

            // itemCode có thể null — chỉ check trùng khi có giá trị
            if (item.getItemCode() != null && !item.getItemCode().isBlank()) {
                item.setItemCode(item.getItemCode().trim());
                String currentTab = (item.getTabCode() == null || item.getTabCode().trim().isEmpty())
                        ? "DEFAULT_TAB"
                        : item.getTabCode().trim();

                Set<String> seenCodesInTab = tabToSeenCodes.computeIfAbsent(currentTab, k -> new HashSet<>());
                if (!seenCodesInTab.add(item.getItemCode())) {
                    String groupName = "DEFAULT_TAB".equals(currentTab)
                            ? "nhóm không có mã tab"
                            : "mã tab [" + currentTab + "]";
                    throw new BusinessException(errorMessage("item-code-duplicate", item.getItemCode(), groupName));
                }
            } else {
                item.setItemCode(null);
            }
        }

        // Tập hợp itemCode hợp lệ (chỉ lấy non-null) — dùng để validate refItemCode
        Set<String> validItemCodes = items.stream()
                .filter(i -> i.getItemCode() != null)
                .map(i -> String.valueOf(i.getItemCode()).trim())
                .collect(Collectors.toSet());

        for (TaxConfigItemDTO item : items) {
            if (CollectionUtils.isEmpty(item.getFormulas())) continue;

            boolean hasTab = item.getTabCode() != null && !item.getTabCode().trim().isEmpty();
            Set<String> scopedValidItemCodes = hasTab
                    ? tabToSeenCodes.getOrDefault(item.getTabCode().trim(), Collections.emptySet())
                    : validItemCodes;

            // Dùng itemName để hiển thị trong error message khi itemCode null
            String itemLabel = !ObjectUtils.isEmpty(item.getItemCode())
                    ? "Chỉ tiêu [" + item.getItemCode() + "]"
                    : "Chỉ tiêu '" + item.getItemName() + "'";

            for (TaxConfigFormulaDTO formula : item.getFormulas()) {
                if (CollectionUtils.isEmpty(formula.getLines())) continue;

                for (TaxConfigFormulaLineDTO line : formula.getLines()) {
                    if (TONG_HOP.equals(item.getItemType())) {
                        if (line.getRefItemCode() == null || line.getRefItemCode().isBlank())
                            throw new BusinessException(errorMessage("ref-item-code-required", itemLabel));
                        if (!scopedValidItemCodes.contains(line.getRefItemCode().trim()))
                            throw new BusinessException(errorMessage("ref-item-code-not-found", itemLabel, line.getRefItemCode()));
                        if (line.getOperation() == null || line.getOperation().isBlank())
                            throw new BusinessException(errorMessage("operation-required", itemLabel));

                    } else if (CHI_TIET.equals(item.getItemType())) {
                        if (line.getFormulaSymbol() == null || line.getFormulaSymbol().isBlank())
                            throw new BusinessException(errorMessage("formula-symbol-required", itemLabel));
                        if (CollectionUtils.isEmpty(line.getAccountCodes()))
                            throw new BusinessException(errorMessage("account-codes-required", itemLabel));
                    }
                }
            }
        }
    }
}
