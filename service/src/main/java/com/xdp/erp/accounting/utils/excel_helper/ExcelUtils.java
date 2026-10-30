package com.xdp.erp.accounting.utils.excel_helper;

import com.aspose.cells.*;
import tools.jackson.databind.ObjectMapper;
import com.xdp.document.utils.Constants;
import com.xdp.erp.accounting.process.ExcelAccountingProcessor;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.process.ExcelSheet;
import com.xdp.erp.accounting.service.export.GLAccountBalanceService;
import com.xdp.erp.accounting.utils.CommonUtils;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelHeaderChildDTO;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelHeaderDTO;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelRowDTO;
import com.xdp.erp.accounting.utils.excel_helper.dto.OutputStreamDTO;

import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MapUtils;
import com.xdp.lib.utils.MessageContext;
import com.xdp.md.sdk.dto.erp.ErpAccountDTO;
import org.apache.commons.compress.archivers.zip.ZipArchiveEntry;
import org.apache.commons.compress.archivers.zip.ZipArchiveOutputStream;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

public class ExcelUtils {

    static Logger LOGGER = LoggerFactory.getLogger(GLAccountBalanceService.class);

    public static final String FILE_PDF = "pdf";
    public static final String FILE_EXCEL = "excel";

    public static List<ExcelHeader> convertToHeaders(Map<String, ExcelHeaderDTO> renderHeaderExcel) {
        List<ExcelHeader> listHeader = new LinkedList<>();

        for (Map.Entry<String, ExcelHeaderDTO> entry : renderHeaderExcel.entrySet()) {
            String key = entry.getKey();
            ExcelHeaderDTO dto = entry.getValue();
            String locate = MessageContext.getMessage(dto.getLocate());

            // Xu ly style cua thang Header cha
            Map<String, Object> styleAlign = new LinkedHashMap<>();
            processStyleAlign(dto.getStyleAlign(), styleAlign, key);

            // Xu ly du lieu Header con
            List<ExcelHeader> children = new ArrayList<>();
            if (dto.getChildren() != null) {
                for (ExcelHeaderChildDTO childDTO : dto.getChildren()) {
                    String childKey = childDTO.getKey();
                    String childLocate = MessageContext.getMessage(childDTO.getLocate());

                    // Xu ly style cua thang Header con
                    Map<String, Object> childStyleAlign = new LinkedHashMap<>();
                    processStyleAlign(childDTO.getStyleAlign(), childStyleAlign, childKey);

                    children.add(new ExcelHeader(childKey, childLocate, childStyleAlign, childDTO.getTypeValue()));
                }
            }

            ExcelHeader header = new ExcelHeader(key, locate, styleAlign, dto.getTypeValue());
            header.setChildren(children);
            listHeader.add(header);
        }

        return listHeader;
    }

    private static void processStyleAlign(Map<String, Object> styleAlign, Map<String, Object> newStyleAlign, String key) {
        newStyleAlign.put("align", styleAlign.getOrDefault("align", StringUtils.EMPTY));

        Double defaultWidth = (Double) styleAlign.getOrDefault("width", Constants.DEFAULT_COLUMN_WIDTH);
        Object widthRow = styleAlign.getOrDefault("widthRow", Collections.emptyMap());
        if (widthRow instanceof Map) {
            Map<String, Double> widthRowMap = (Map<String, Double>) widthRow;
            Double lengthWidth = widthRowMap.get(key);
            if (lengthWidth != null) {
                newStyleAlign.put("width", lengthWidth);
            } else {
                newStyleAlign.put("width", defaultWidth);
            }
        } else {
            newStyleAlign.put("width", defaultWidth);
        }
    }

    public static void putAmountToRowData(Map<String, Object> rowData, String key, double amount) {
        rowData.put(key, ObjectUtils.isNotEmpty(amount) && amount != 0
                ? BigDecimal.valueOf(amount)
                : BigDecimal.ZERO
        );
    }

    public static void putAmountToRowData(Map<String, Object> rowData, String key, BigDecimal amount) {
        rowData.put(key, ObjectUtils.isNotEmpty(amount) ? amount : BigDecimal.ZERO);
    }

    public static void putAmountToRowDataV2(Map<String, Object> rowData, String key, BigDecimal amount) {
        rowData.put(key, ObjectUtils.isNotEmpty(amount) ? amount : BigDecimal.ZERO);
    }

    public static void putNumberToRowData(Map<String, Object> rowData, String key, Integer number) {
        if (number == null) {
            rowData.put(key, null);      // hoặc "" tùy engine
            return;
        }
        // Nếu = 0 thì không hiển thị
        if (number <= 0) {
            rowData.put(key, null);
            return;
        }
        // Nếu khác 0 -> put bình thường
        rowData.put(key, number);
    }

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("dd/MM/yyyy")
                    .withZone(ZoneOffset.UTC);

    public static String formatDate(Instant date) {
        if (date == null) {
            return "";
        }

        return date.atZone(ZoneId.of("Asia/Ho_Chi_Minh"))
                .format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
    }

    public static String getAccountNames(Map<Long, ErpAccountDTO> ErpAccountDTOS, Set<Long> accountIds) {
        if (ObjectUtils.isEmpty(accountIds)) return "";
        return accountIds.stream()
                .map(ErpAccountDTOS::get)                // lấy ErpAccountDTO theo id
                .filter(Objects::nonNull)              // bỏ null nếu id không tồn tại
                .map(ErpAccountDTO::getAccountName)              // lấy name
                .filter(Objects::nonNull)              // bỏ name null (nếu có)
                .collect(Collectors.joining(", "));    // nối bằng dấu phẩy
    }


    public static String formatAmountWithParentheses1(BigDecimal amount) {
        // So am moi co ngoac
        if (amount.compareTo(BigDecimal.ZERO) > 0) {
            return CommonUtils.formatAmount(amount);
        } else if (amount.compareTo(BigDecimal.ZERO) < 0) {
            return "(" + CommonUtils.formatAmount(amount.abs()) + ")";
        } else {
            return "0";
        }
    }

    public static String formatAmountWithParentheses2(BigDecimal amount) {
        // So am moi co ngoac
        if (amount.compareTo(BigDecimal.ZERO) > 0) {
            return "(" + CommonUtils.formatAmount(amount) + ")";
        } else if (amount.compareTo(BigDecimal.ZERO) < 0) {
            return CommonUtils.formatAmount(amount.abs());
        } else {
            return "0";
        }
    }

    public static String formattedValueAmount(BigDecimal amount) {
        if (amount.doubleValue() > 0) {
            return CommonUtils.formatAmount(amount);
        } else if (amount.doubleValue() < 0) {
            return CommonUtils.formatAmount(amount.abs());
        } else {
            return StringUtils.EMPTY;
        }
    }

    public static <T> T convertJsonToDTO(String jsonData, Class<T> clazz) {
        T dto;

        try {
            ObjectMapper objectMapper = new ObjectMapper();
            jsonData = jsonData.replace("\n", StringUtils.EMPTY).replace(" ", StringUtils.EMPTY);
            dto = objectMapper.readValue(jsonData, clazz);
        } catch (Exception e) {
            LOGGER.error(e.getMessage());
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.error_convert_json);
        }

        return dto;
    }
    public static boolean shouldDisplayBlank(BigDecimal value) {
        return value == null || value.compareTo(BigDecimal.ZERO) == 0;
    }

    /** Các cột tiền bằng 0 (hoặc null) để trống khi xuất Excel, không hiện số 0. */
    public static void blankZeroAmounts(Map<String, Object> rowData, String... keys) {
        for (String key : keys) {
            Object value = rowData.get(key);
            if (value == null || (value instanceof BigDecimal amount && shouldDisplayBlank(amount))) {
                rowData.put(key, null);
            }
        }
    }


    public static void createReportHeaderAspose(com.aspose.cells.Workbook workbook,
                                                Map<String, Object> headerData) throws Exception {
        com.aspose.cells.Worksheet sheet = workbook.getWorksheets().get(0);
        com.aspose.cells.Cells cells = sheet.getCells();

        // ======= STYLE =======
        com.aspose.cells.Style leftStyle = workbook.createStyle();
        leftStyle.getFont().setName("Times New Roman");
        leftStyle.getFont().setSize(12);
        leftStyle.setHorizontalAlignment(TextAlignmentType.LEFT);

        com.aspose.cells.Style boldLeftStyle = workbook.createStyle();
        boldLeftStyle.copy(leftStyle);
        boldLeftStyle.getFont().setBold(true);

        com.aspose.cells.Style rightStyle = workbook.createStyle();
        rightStyle.copy(leftStyle);
        rightStyle.setHorizontalAlignment(TextAlignmentType.RIGHT);

        com.aspose.cells.Style titleStyle = workbook.createStyle();
        titleStyle.getFont().setName("Times New Roman");
        titleStyle.getFont().setSize(14);
        titleStyle.getFont().setBold(true);
        titleStyle.setHorizontalAlignment(TextAlignmentType.CENTER);
        titleStyle.setVerticalAlignment(TextAlignmentType.CENTER);

        com.aspose.cells.Style italicRightStyle = workbook.createStyle();
        italicRightStyle.copy(rightStyle);
        italicRightStyle.getFont().setItalic(true);
        italicRightStyle.getFont().setSize(12);

        com.aspose.cells.Style italicCenterStyle = workbook.createStyle();
        italicCenterStyle.getFont().setName("Times New Roman");
        italicCenterStyle.getFont().setSize(12);
        italicCenterStyle.getFont().setItalic(true);
        italicCenterStyle.setHorizontalAlignment(TextAlignmentType.CENTER);
        italicCenterStyle.setVerticalAlignment(TextAlignmentType.CENTER);

        com.aspose.cells.Style boldCenterStyle = workbook.createStyle();
        boldCenterStyle.getFont().setName("Times New Roman");
        boldCenterStyle.getFont().setSize(12);
        boldCenterStyle.getFont().setBold(true);
        boldCenterStyle.setHorizontalAlignment(TextAlignmentType.CENTER);
        boldCenterStyle.setVerticalAlignment(TextAlignmentType.CENTER);

        int row = 0;

        // ======= CỘT TRÁI =======
        cells.get(row, 0).setValue("Đơn vị báo cáo: " + headerData.getOrDefault("companyName", ""));
        cells.get(row, 0).setStyle(boldLeftStyle);
        row++;

        cells.get(row, 0).setValue("Địa chỉ: " + headerData.getOrDefault("address", ""));
        cells.get(row, 0).setStyle(boldLeftStyle);

        // ======= MẪU SỐ (GÓC PHẢI TRÊN) =======
        String formNo = (String) headerData.get("formNo");
        String circularInfo = (String) headerData.get("circularInfo");
        if (StringUtils.isNotBlank(formNo) || StringUtils.isNotBlank(circularInfo)) {
            com.aspose.cells.Style formNoStyle = workbook.createStyle();
            formNoStyle.getFont().setName("Times New Roman");
            formNoStyle.getFont().setSize(11);
            formNoStyle.getFont().setBold(true);
            formNoStyle.setHorizontalAlignment(TextAlignmentType.CENTER);
            formNoStyle.setVerticalAlignment(TextAlignmentType.CENTER);

            com.aspose.cells.Style circularStyle = workbook.createStyle();
            circularStyle.getFont().setName("Times New Roman");
            circularStyle.getFont().setSize(10);
            circularStyle.getFont().setItalic(true);
            circularStyle.setTextWrapped(true);
            circularStyle.setHorizontalAlignment(TextAlignmentType.CENTER);
            circularStyle.setVerticalAlignment(TextAlignmentType.CENTER);

            int startCol = 6;
            int totalCols = 4;

            if (StringUtils.isNotBlank(formNo)) {
                cells.merge(0, startCol, 1, totalCols);
                cells.get(0, startCol).setValue(formNo);
                cells.get(0, startCol).setStyle(formNoStyle);
                sheet.getCells().setRowHeight(0, 20);
            }

            if (StringUtils.isNotBlank(circularInfo)) {
                cells.merge(1, startCol, 2, totalCols);
                cells.get(1, startCol).setValue(circularInfo);
                cells.get(1, startCol).setStyle(circularStyle);
                sheet.getCells().setRowHeight(1, 18);
                sheet.getCells().setRowHeight(2, 18);
            }
        }

        row += 2;

        // ======= TIÊU ĐỀ CHÍNH =======
        int titleRow = row;
        cells.get(titleRow, 0).setValue(headerData.getOrDefault("reportTitle", "BÁO CÁO SỐ DƯ TÀI KHOẢN"));
        cells.merge(titleRow, 0, 1, 9);
        cells.get(titleRow, 0).setStyle(titleStyle);
        sheet.getCells().setRowHeight(titleRow, 25);
        row++;

        // ======= DÒNG TÀI KHOẢN (Mã - Tên tài khoản) =======
        String accountCodeAndName = headerData.getOrDefault("account", "").toString();
        if (!accountCodeAndName.isEmpty()) {
            cells.get(row, 0).setValue("Tài khoản: " + accountCodeAndName);
            cells.merge(row, 0, 1, 9);
            cells.get(row, 0).setStyle(boldCenterStyle);
            sheet.getCells().setRowHeight(row, 18);
            row++;
        }

        // ======= DÒNG KỲ BÁO CÁO =======
        String fromDate = headerData.getOrDefault("fromDate", "").toString();
        String toDate = headerData.getOrDefault("toDate", "").toString();
        cells.get(row, 0).setValue("Từ ngày " + fromDate + " đến ngày " + toDate);
        cells.merge(row, 0, 1, 9);
        cells.get(row, 0).setStyle(italicCenterStyle);
        sheet.getCells().setRowHeight(row, 18);
        row++;

        // ======= CHỪA KHOẢNG TRỐNG TRƯỚC TABLE =======
        cells.get(row, 3).setValue("");
        sheet.getCells().setRowHeight(row + 1, 10);
        sheet.setGridlinesVisible(false);
    }

    public static void createCashFlowHeaderAspose(com.aspose.cells.Workbook workbook,
                                                  Map<String, Object> headerData) throws Exception {
        com.aspose.cells.Worksheet sheet = workbook.getWorksheets().get(0);
        com.aspose.cells.Cells cells = sheet.getCells();

        // ======= STYLES =======
        com.aspose.cells.Style baseStyle = workbook.createStyle();
        baseStyle.getFont().setName("Times New Roman");

        com.aspose.cells.Style boldLeftStyle = workbook.createStyle();
        boldLeftStyle.copy(baseStyle);
        boldLeftStyle.getFont().setSize(11);
        boldLeftStyle.getFont().setBold(true);
        boldLeftStyle.setHorizontalAlignment(TextAlignmentType.LEFT);
        boldLeftStyle.setVerticalAlignment(TextAlignmentType.CENTER);

        com.aspose.cells.Style titleStyle = workbook.createStyle();
        titleStyle.copy(baseStyle);
        titleStyle.getFont().setSize(14);
        titleStyle.getFont().setBold(true);
        titleStyle.setHorizontalAlignment(TextAlignmentType.CENTER);
        titleStyle.setVerticalAlignment(TextAlignmentType.CENTER);

        com.aspose.cells.Style subtitleStyle = workbook.createStyle();
        subtitleStyle.copy(baseStyle);
        subtitleStyle.getFont().setSize(11);
        subtitleStyle.setTextWrapped(true);
        subtitleStyle.setHorizontalAlignment(TextAlignmentType.CENTER);
        subtitleStyle.setVerticalAlignment(TextAlignmentType.CENTER);

        com.aspose.cells.Style unitStyle = workbook.createStyle();
        unitStyle.copy(baseStyle);
        unitStyle.getFont().setSize(11);
        unitStyle.getFont().setItalic(true);
        unitStyle.setHorizontalAlignment(TextAlignmentType.RIGHT);
        unitStyle.setVerticalAlignment(TextAlignmentType.CENTER);

        // ======= CỘT TRÁI (Đơn vị báo cáo & Địa chỉ) =======
        String companyName = (String) headerData.getOrDefault("companyName", "");
        String companyAddress = (String) headerData.getOrDefault("companyAddress", "");
        if (StringUtils.isBlank(companyAddress)) {
            companyAddress = (String) headerData.getOrDefault("address", "");
        }

        cells.get(0, 0).setValue(StringUtils.isNotBlank(companyName)
                ? "Đơn vị báo cáo: " + companyName
                : "Đơn vị báo cáo:..........................");
        cells.get(0, 0).setStyle(boldLeftStyle);
        sheet.getCells().setRowHeight(0, 20);

        cells.get(1, 0).setValue(StringUtils.isNotBlank(companyAddress)
                ? "Địa chỉ: " + companyAddress
                : "Địa chỉ:..................................");
        cells.get(1, 0).setStyle(boldLeftStyle);
        sheet.getCells().setRowHeight(1, 20);

        // ======= MẪU SỐ (GÓC PHẢI TRÊN - KHUNG C1:E3, CĂN ĐÚNG MÉP PHẢI BẢNG CỘT E) =======
        int boxStartRow = 0;
        int boxStartCol = 2; // Cột C (index 2)
        int boxRowCount = 3; // Dòng 1, 2, 3 (index 0, 1, 2)
        int boxColCount = 3; // Cột C, D, E (index 2, 3, 4) -> mép phải trùng với mép phải cột E

        com.aspose.cells.Style boxStyle = workbook.createStyle();
        boxStyle.copy(baseStyle);
        boxStyle.getFont().setSize(10);
        boxStyle.setTextWrapped(true);
        boxStyle.setHorizontalAlignment(TextAlignmentType.CENTER);
        boxStyle.setVerticalAlignment(TextAlignmentType.CENTER);
        boxStyle.setBorder(BorderType.TOP_BORDER, CellBorderType.THIN, com.aspose.cells.Color.getBlack());
        boxStyle.setBorder(BorderType.BOTTOM_BORDER, CellBorderType.THIN, com.aspose.cells.Color.getBlack());
        boxStyle.setBorder(BorderType.LEFT_BORDER, CellBorderType.THIN, com.aspose.cells.Color.getBlack());
        boxStyle.setBorder(BorderType.RIGHT_BORDER, CellBorderType.THIN, com.aspose.cells.Color.getBlack());

        for (int r = boxStartRow; r < boxStartRow + boxRowCount; r++) {
            for (int c = boxStartCol; c < boxStartCol + boxColCount; c++) {
                cells.get(r, c).setStyle(boxStyle);
            }
        }

        cells.merge(boxStartRow, boxStartCol, boxRowCount, boxColCount);

        com.aspose.cells.Cell boxCell = cells.get(boxStartRow, boxStartCol);
        String formTitle = "Mẫu số B 03 - DN";
        String formDesc = "(Kèm theo Thông tư số 99/2025/TT-BTC ngày 27 tháng 10 năm 2025 của Bộ trưởng Bộ Tài chính)";
        String fullBoxText = formTitle + "\n" + formDesc;
        boxCell.setValue(fullBoxText);
        boxCell.setStyle(boxStyle);

        try {
            int titleLen = formTitle.length();
            if (boxCell.getStringValue().length() >= titleLen) {
                boxCell.characters(0, titleLen).getFont().setBold(true);
                boxCell.characters(0, titleLen).getFont().setSize(11);
            }
            int descLen = formDesc.length();
            if (boxCell.getStringValue().length() >= titleLen + 1 + descLen) {
                boxCell.characters(titleLen + 1, descLen).getFont().setItalic(true);
                boxCell.characters(titleLen + 1, descLen).getFont().setSize(10);
            }
        } catch (Exception ignored) {}

        sheet.getCells().setRowHeight(0, 20);
        sheet.getCells().setRowHeight(1, 20);
        sheet.getCells().setRowHeight(2, 20);

        // ======= TIÊU ĐỀ CHÍNH (DÒNG 4, index 3) - Căn giữa trên đúng 5 cột của bảng (A..E) =======
        cells.merge(3, 0, 1, 5);
        cells.get(3, 0).setValue("BÁO CÁO LƯU CHUYỂN TIỀN TỆ");
        cells.get(3, 0).setStyle(titleStyle);
        sheet.getCells().setRowHeight(3, 25);

        // ======= DÒNG PHƯƠNG PHÁP & KỲ BÁO CÁO (DÒNG 5, index 4) - Căn giữa trên đúng 5 cột của bảng (A..E) =======
        String reportCode = (String) headerData.getOrDefault("reportCode", "");
        String methodText = "BCLCTTGT".equalsIgnoreCase(reportCode)
                ? "(Theo phương pháp gián tiếp) (*)"
                : "(Theo phương pháp trực tiếp) (*)";

        String fromDate = (String) headerData.getOrDefault("fromDate", "");
        String toDate = (String) headerData.getOrDefault("toDate", "");
        String periodText = (StringUtils.isNotBlank(fromDate) && StringUtils.isNotBlank(toDate))
                ? "Kỳ kế toán từ ngày " + fromDate + " đến ngày " + toDate
                : "Kỳ kế toán từ ngày .... đến ngày ... ..";

        String fullSubtitle = methodText + "\n" + periodText;
        cells.merge(4, 0, 1, 5);
        com.aspose.cells.Cell subtitleCell = cells.get(4, 0);
        subtitleCell.setValue(fullSubtitle);
        subtitleCell.setStyle(subtitleStyle);
        try {
            int mLen = methodText.length();
            if (subtitleCell.getStringValue().length() >= mLen) {
                subtitleCell.characters(0, mLen).getFont().setBold(true);
                subtitleCell.characters(0, mLen).getFont().setItalic(true);
                subtitleCell.characters(0, mLen).getFont().setSize(11);
            }
            int pLen = periodText.length();
            if (subtitleCell.getStringValue().length() >= mLen + 1 + pLen) {
                subtitleCell.characters(mLen + 1, pLen).getFont().setItalic(true);
                subtitleCell.characters(mLen + 1, pLen).getFont().setSize(11);
            }
        } catch (Exception ignored) {}
        sheet.getCells().setRowHeight(4, 35);

        // Dòng 6 (index 5) trống
        sheet.getCells().setRowHeight(5, 15);

        // ======= ĐƠN VỊ TÍNH (DÒNG 7, index 6) - Căn phải Cột E (index 4) =======
        String currencyName = (String) headerData.getOrDefault("localCurrency", "");
        cells.get(6, 4).setValue(StringUtils.isNotBlank(currencyName)
                ? "Đơn vị tính: " + currencyName
                : "Đơn vị tính:...........");
        cells.get(6, 4).setStyle(unitStyle);
        sheet.getCells().setRowHeight(6, 20);

        sheet.setGridlinesVisible(true);
    }

    public static void createCashFlowFooter(com.aspose.cells.Workbook workbook,
                                            Map<String, Object> footerData,
                                            int lastDataRow) throws Exception {
        com.aspose.cells.Worksheet sheet = workbook.getWorksheets().get(0);
        com.aspose.cells.Cells cells = sheet.getCells();

        com.aspose.cells.Style baseStyle = workbook.createStyle();
        baseStyle.getFont().setName("Times New Roman");

        com.aspose.cells.Style italicLeftStyle = workbook.createStyle();
        italicLeftStyle.copy(baseStyle);
        italicLeftStyle.getFont().setSize(11);
        italicLeftStyle.getFont().setItalic(true);
        italicLeftStyle.setHorizontalAlignment(TextAlignmentType.LEFT);
        italicLeftStyle.setVerticalAlignment(TextAlignmentType.CENTER);

        // Dotted styles for signature block
        com.aspose.cells.Style dottedStyle = workbook.createStyle();
        dottedStyle.copy(baseStyle);
        dottedStyle.setBorder(BorderType.TOP_BORDER, CellBorderType.DOTTED, com.aspose.cells.Color.getBlack());
        dottedStyle.setBorder(BorderType.BOTTOM_BORDER, CellBorderType.DOTTED, com.aspose.cells.Color.getBlack());
        dottedStyle.setBorder(BorderType.LEFT_BORDER, CellBorderType.DOTTED, com.aspose.cells.Color.getBlack());
        dottedStyle.setBorder(BorderType.RIGHT_BORDER, CellBorderType.DOTTED, com.aspose.cells.Color.getBlack());

        com.aspose.cells.Style boldDottedCenterStyle = workbook.createStyle();
        boldDottedCenterStyle.copy(dottedStyle);
        boldDottedCenterStyle.getFont().setSize(11);
        boldDottedCenterStyle.getFont().setBold(true);
        boldDottedCenterStyle.setHorizontalAlignment(TextAlignmentType.CENTER);
        boldDottedCenterStyle.setVerticalAlignment(TextAlignmentType.CENTER);

        com.aspose.cells.Style italicDottedCenterStyle = workbook.createStyle();
        italicDottedCenterStyle.copy(dottedStyle);
        italicDottedCenterStyle.getFont().setSize(11);
        italicDottedCenterStyle.getFont().setItalic(true);
        italicDottedCenterStyle.setHorizontalAlignment(TextAlignmentType.CENTER);
        italicDottedCenterStyle.setVerticalAlignment(TextAlignmentType.CENTER);

        // Dòng trống ngay sau bảng (tương ứng dòng 46)
        sheet.getCells().setRowHeight(lastDataRow + 1, 15);

        // DÒNG GHI CHÚ (dòng 47: noteRow = lastDataRow + 2)
        int noteRow = lastDataRow + 2;
        cells.get(noteRow, 0).setValue("Ghi chú: Các chỉ tiêu không có số liệu thì doanh nghiệp không phải trình bày nhưng không được đánh lại “Mã số” chỉ tiêu.");
        cells.get(noteRow, 0).setStyle(italicLeftStyle);
        sheet.getCells().setRowHeight(noteRow, 20);

        // Dòng trống trước dòng ngày phê duyệt (dòng 48: noteRow + 1)
        sheet.getCells().setRowHeight(noteRow + 1, 15);

        // DÒNG PHÊ DUYỆT (dòng 49: dateRow = noteRow + 2)
        int dateRow = noteRow + 2;
        cells.get(dateRow, 1).setValue("Phê duyệt, ngày... ... tháng... ... năm... ... ..");
        cells.get(dateRow, 1).setStyle(italicLeftStyle);
        sheet.getCells().setRowHeight(dateRow, 22);

        // Dòng trống trước khối ký (dòng 50: dateRow + 1)
        sheet.getCells().setRowHeight(dateRow + 1, 15);

        // KHỐI KÝ TÊN (dòng 51: sigRow = dateRow + 2) - gồm 7 dòng (dòng 51 đến 57)
        int sigRow = dateRow + 2;

        // Dòng tiêu đề chữ ký (dòng 51)
        cells.get(sigRow, 0).setValue("NGƯỜI LẬP");
        cells.get(sigRow, 0).setStyle(boldDottedCenterStyle);

        cells.get(sigRow, 1).setStyle(boldDottedCenterStyle);
        cells.get(sigRow, 2).setStyle(boldDottedCenterStyle);
        cells.merge(sigRow, 1, 1, 2);
        cells.get(sigRow, 1).setValue("KẾ TOÁN TRƯỞNG");
        cells.get(sigRow, 1).setStyle(boldDottedCenterStyle);

        cells.get(sigRow, 3).setStyle(boldDottedCenterStyle);
        cells.get(sigRow, 4).setStyle(boldDottedCenterStyle);
        cells.merge(sigRow, 3, 1, 2);
        cells.get(sigRow, 3).setValue("NGƯỜI ĐẠI DIỆN THEO PHÁP LUẬT");
        cells.get(sigRow, 3).setStyle(boldDottedCenterStyle);
        sheet.getCells().setRowHeight(sigRow, 22);

        // Dòng phụ (Ký, họ tên) (dòng 52)
        int subRow = sigRow + 1;
        cells.get(subRow, 0).setValue("(Ký, họ tên)");
        cells.get(subRow, 0).setStyle(italicDottedCenterStyle);

        cells.get(subRow, 1).setStyle(italicDottedCenterStyle);
        cells.get(subRow, 2).setStyle(italicDottedCenterStyle);
        cells.merge(subRow, 1, 1, 2);
        cells.get(subRow, 1).setValue("(Ký, họ tên)");
        cells.get(subRow, 1).setStyle(italicDottedCenterStyle);

        cells.get(subRow, 3).setStyle(italicDottedCenterStyle);
        cells.get(subRow, 4).setStyle(italicDottedCenterStyle);
        cells.merge(subRow, 3, 1, 2);
        cells.get(subRow, 3).setValue("(Ký, họ tên, đóng dấu)");
        cells.get(subRow, 3).setStyle(italicDottedCenterStyle);
        sheet.getCells().setRowHeight(subRow, 20);

        // 5 dòng trống cho chữ ký (sigRow + 2 .. sigRow + 6 / dòng 53 đến 57) có viền chấm
        for (int r = sigRow + 2; r <= sigRow + 6; r++) {
            cells.get(r, 0).setStyle(dottedStyle);

            cells.get(r, 1).setStyle(dottedStyle);
            cells.get(r, 2).setStyle(dottedStyle);
            cells.merge(r, 1, 1, 2);

            cells.get(r, 3).setStyle(dottedStyle);
            cells.get(r, 4).setStyle(dottedStyle);
            cells.merge(r, 3, 1, 2);

            sheet.getCells().setRowHeight(r, 18);
        }
    }

    public static void createIncomeStatementHeaderAspose(com.aspose.cells.Workbook workbook,
                                                         Map<String, Object> headerData) throws Exception {
        com.aspose.cells.Worksheet sheet = workbook.getWorksheets().get(0);
        com.aspose.cells.Cells cells = sheet.getCells();

        // ======= STYLES =======
        com.aspose.cells.Style baseStyle = workbook.createStyle();
        baseStyle.getFont().setName("Times New Roman");

        com.aspose.cells.Style boldLeftStyle = workbook.createStyle();
        boldLeftStyle.copy(baseStyle);
        boldLeftStyle.getFont().setSize(11);
        boldLeftStyle.getFont().setBold(true);
        boldLeftStyle.setHorizontalAlignment(TextAlignmentType.LEFT);
        boldLeftStyle.setVerticalAlignment(TextAlignmentType.CENTER);

        com.aspose.cells.Style titleStyle = workbook.createStyle();
        titleStyle.copy(baseStyle);
        titleStyle.getFont().setSize(14);
        titleStyle.getFont().setBold(true);
        titleStyle.setHorizontalAlignment(TextAlignmentType.CENTER);
        titleStyle.setVerticalAlignment(TextAlignmentType.CENTER);

        com.aspose.cells.Style italicCenterStyle11 = workbook.createStyle();
        italicCenterStyle11.copy(baseStyle);
        italicCenterStyle11.getFont().setSize(11);
        italicCenterStyle11.getFont().setItalic(true);
        italicCenterStyle11.setHorizontalAlignment(TextAlignmentType.CENTER);
        italicCenterStyle11.setVerticalAlignment(TextAlignmentType.CENTER);

        com.aspose.cells.Style unitStyle = workbook.createStyle();
        unitStyle.copy(baseStyle);
        unitStyle.getFont().setSize(11);
        unitStyle.getFont().setItalic(true);
        unitStyle.setHorizontalAlignment(TextAlignmentType.LEFT);
        unitStyle.setVerticalAlignment(TextAlignmentType.CENTER);

        // ======= CỘT TRÁI (Đơn vị báo cáo & Địa chỉ) =======
        String companyName = (String) headerData.getOrDefault("companyName", "");
        String companyAddress = (String) headerData.getOrDefault("companyAddress", "");
        if (StringUtils.isBlank(companyAddress)) {
            companyAddress = (String) headerData.getOrDefault("address", "");
        }

        cells.get(0, 0).setValue(StringUtils.isNotBlank(companyName)
                ? "Đơn vị báo cáo: " + companyName
                : "Đơn vị báo cáo:..........................");
        cells.get(0, 0).setStyle(boldLeftStyle);
        sheet.getCells().setRowHeight(0, 22);

        cells.get(1, 0).setValue(StringUtils.isNotBlank(companyAddress)
                ? "Địa chỉ: " + companyAddress
                : "Địa chỉ:..................................");
        cells.get(1, 0).setStyle(boldLeftStyle);
        sheet.getCells().setRowHeight(1, 35);

        // ======= MẪU SỐ (GÓC PHẢI TRÊN - KHUNG C1:E3, CĂN ĐÚNG MÉP PHẢI BẢNG CỘT E) =======
        int boxStartRow = 0;
        int boxStartCol = 2; // Cột C (index 2)
        int boxRowCount = 3; // Dòng 1, 2, 3 (index 0, 1, 2)
        int boxColCount = 3; // Cột C, D, E (index 2, 3, 4) -> mép phải trùng với mép phải cột E

        com.aspose.cells.Style boxStyle = workbook.createStyle();
        boxStyle.copy(baseStyle);
        boxStyle.getFont().setSize(10);
        boxStyle.setTextWrapped(true);
        boxStyle.setHorizontalAlignment(TextAlignmentType.CENTER);
        boxStyle.setVerticalAlignment(TextAlignmentType.CENTER);
        boxStyle.setBorder(BorderType.TOP_BORDER, CellBorderType.THIN, com.aspose.cells.Color.getBlack());
        boxStyle.setBorder(BorderType.BOTTOM_BORDER, CellBorderType.THIN, com.aspose.cells.Color.getBlack());
        boxStyle.setBorder(BorderType.LEFT_BORDER, CellBorderType.THIN, com.aspose.cells.Color.getBlack());
        boxStyle.setBorder(BorderType.RIGHT_BORDER, CellBorderType.THIN, com.aspose.cells.Color.getBlack());

        for (int r = boxStartRow; r < boxStartRow + boxRowCount; r++) {
            for (int c = boxStartCol; c < boxStartCol + boxColCount; c++) {
                cells.get(r, c).setStyle(boxStyle);
            }
        }

        cells.merge(boxStartRow, boxStartCol, boxRowCount, boxColCount);

        com.aspose.cells.Cell boxCell = cells.get(boxStartRow, boxStartCol);
        String formTitle = "Mẫu số B 02 - DN";
        String formDesc = "(Kèm theo Thông tư số 99/2025/TT-BTC ngày 27 tháng 10 năm 2025 của Bộ trưởng Bộ Tài chính)";
        String fullBoxText = formTitle + "\n" + formDesc;
        boxCell.setValue(fullBoxText);
        boxCell.setStyle(boxStyle);

        try {
            int titleLen = formTitle.length();
            if (boxCell.getStringValue().length() >= titleLen) {
                boxCell.characters(0, titleLen).getFont().setBold(true);
                boxCell.characters(0, titleLen).getFont().setSize(11);
            }
            int descLen = formDesc.length();
            if (boxCell.getStringValue().length() >= titleLen + 1 + descLen) {
                boxCell.characters(titleLen + 1, descLen).getFont().setItalic(true);
                boxCell.characters(titleLen + 1, descLen).getFont().setSize(10);
            }
        } catch (Exception ignored) {}

        sheet.getCells().setRowHeight(0, 20);
        sheet.getCells().setRowHeight(1, 20);
        sheet.getCells().setRowHeight(2, 20);

        // Dòng 4 (index 3) trống
        sheet.getCells().setRowHeight(3, 15);

        // ======= TIÊU ĐỀ CHÍNH (DÒNG 5, index 4) - Căn giữa trên đúng 5 cột của bảng (A..E) =======
        cells.merge(4, 0, 1, 5);
        cells.get(4, 0).setValue("BÁO CÁO KẾT QUẢ HOẠT ĐỘNG KINH DOANH");
        cells.get(4, 0).setStyle(titleStyle);
        sheet.getCells().setRowHeight(4, 25);

        // ======= DÒNG KỲ BÁO CÁO (DÒNG 6, index 5) - Căn giữa trên đúng 5 cột của bảng (A..E) =======
        String fromDate = (String) headerData.getOrDefault("fromDate", "");
        String toDate = (String) headerData.getOrDefault("toDate", "");
        String periodText = (StringUtils.isNotBlank(fromDate) && StringUtils.isNotBlank(toDate))
                ? "Kỳ kế toán từ ngày " + fromDate + " đến ngày " + toDate
                : "Kỳ kế toán từ ngày.... đến ngày...";

        cells.merge(5, 0, 1, 5);
        cells.get(5, 0).setValue(periodText);
        cells.get(5, 0).setStyle(italicCenterStyle11);
        sheet.getCells().setRowHeight(5, 20);

        // Dòng 7 (index 6) trống
        sheet.getCells().setRowHeight(6, 15);

        // ======= ĐƠN VỊ TÍNH (DÒNG 8, index 7) - Cột D (index 3) =======
        String currencyName = (String) headerData.getOrDefault("localCurrency", "");
        cells.get(7, 3).setValue(StringUtils.isNotBlank(currencyName)
                ? "Đơn vị tính: " + currencyName
                : "Đơn vị tính: ...");
        cells.get(7, 3).setStyle(unitStyle);
        sheet.getCells().setRowHeight(7, 20);

        sheet.setGridlinesVisible(true);
    }

    public static void createIncomeStatementFooter(com.aspose.cells.Workbook workbook,
                                                    Map<String, Object> footerData,
                                                    int lastDataRow) throws Exception {
        com.aspose.cells.Worksheet sheet = workbook.getWorksheets().get(0);
        com.aspose.cells.Cells cells = sheet.getCells();

        com.aspose.cells.Style baseStyle = workbook.createStyle();
        baseStyle.getFont().setName("Times New Roman");

        com.aspose.cells.Style italicLeftStyle = workbook.createStyle();
        italicLeftStyle.copy(baseStyle);
        italicLeftStyle.getFont().setSize(11);
        italicLeftStyle.getFont().setItalic(true);
        italicLeftStyle.setHorizontalAlignment(TextAlignmentType.LEFT);
        italicLeftStyle.setVerticalAlignment(TextAlignmentType.CENTER);

        // Dotted styles for signature block
        com.aspose.cells.Style dottedStyle = workbook.createStyle();
        dottedStyle.copy(baseStyle);
        dottedStyle.setBorder(BorderType.TOP_BORDER, CellBorderType.DOTTED, com.aspose.cells.Color.getBlack());
        dottedStyle.setBorder(BorderType.BOTTOM_BORDER, CellBorderType.DOTTED, com.aspose.cells.Color.getBlack());
        dottedStyle.setBorder(BorderType.LEFT_BORDER, CellBorderType.DOTTED, com.aspose.cells.Color.getBlack());
        dottedStyle.setBorder(BorderType.RIGHT_BORDER, CellBorderType.DOTTED, com.aspose.cells.Color.getBlack());

        com.aspose.cells.Style boldDottedCenterStyle = workbook.createStyle();
        boldDottedCenterStyle.copy(dottedStyle);
        boldDottedCenterStyle.getFont().setSize(11);
        boldDottedCenterStyle.getFont().setBold(true);
        boldDottedCenterStyle.setHorizontalAlignment(TextAlignmentType.CENTER);
        boldDottedCenterStyle.setVerticalAlignment(TextAlignmentType.CENTER);

        com.aspose.cells.Style italicDottedCenterStyle = workbook.createStyle();
        italicDottedCenterStyle.copy(dottedStyle);
        italicDottedCenterStyle.getFont().setSize(11);
        italicDottedCenterStyle.getFont().setItalic(true);
        italicDottedCenterStyle.setHorizontalAlignment(TextAlignmentType.CENTER);
        italicDottedCenterStyle.setVerticalAlignment(TextAlignmentType.CENTER);

        // 2 dòng trống sau bảng dữ liệu (tương ứng dòng 33, 34)
        sheet.getCells().setRowHeight(lastDataRow + 1, 15);
        sheet.getCells().setRowHeight(lastDataRow + 2, 15);

        // DÒNG 35: Ghi chú (*) và Phê duyệt (dateRow = lastDataRow + 3)
        int dateRow = lastDataRow + 3;
        cells.get(dateRow, 0).setValue("(*) Chỉ áp dụng tại công ty cổ phần");
        cells.get(dateRow, 0).setStyle(italicLeftStyle);

        cells.get(dateRow, 1).setValue("Phê duyệt, ngày... ... tháng... ... năm ... ... ..");
        cells.get(dateRow, 1).setStyle(italicLeftStyle);
        sheet.getCells().setRowHeight(dateRow, 22);

        // 3 dòng trống trước khi ký (tương ứng dòng 36, 37, 38)
        sheet.getCells().setRowHeight(dateRow + 1, 15);
        sheet.getCells().setRowHeight(dateRow + 2, 15);
        sheet.getCells().setRowHeight(dateRow + 3, 15);

        // KHỐI KÝ TÊN (sigRow = dateRow + 4) - gồm 6 dòng (tương ứng row 39 đến 44)
        int sigRow = dateRow + 4;

        // Dòng tiêu đề chữ ký (sigRow / dòng 39)
        cells.get(sigRow, 0).setValue("NGƯỜI LẬP");
        cells.get(sigRow, 0).setStyle(boldDottedCenterStyle);

        cells.get(sigRow, 1).setStyle(boldDottedCenterStyle);
        cells.get(sigRow, 2).setStyle(boldDottedCenterStyle);
        cells.merge(sigRow, 1, 1, 2);
        cells.get(sigRow, 1).setValue("KẾ TOÁN TRƯỞNG");
        cells.get(sigRow, 1).setStyle(boldDottedCenterStyle);

        cells.get(sigRow, 3).setStyle(boldDottedCenterStyle);
        cells.get(sigRow, 4).setStyle(boldDottedCenterStyle);
        cells.merge(sigRow, 3, 1, 2);
        cells.get(sigRow, 3).setValue("NGƯỜI ĐẠI DIỆN THEO PHÁP LUẬT");
        cells.get(sigRow, 3).setStyle(boldDottedCenterStyle);
        sheet.getCells().setRowHeight(sigRow, 22);

        // Dòng phụ (Ký, họ tên) (sigRow + 1 / dòng 40)
        int subRow = sigRow + 1;
        cells.get(subRow, 0).setValue("(Ký, họ tên)");
        cells.get(subRow, 0).setStyle(italicDottedCenterStyle);

        cells.get(subRow, 1).setStyle(italicDottedCenterStyle);
        cells.get(subRow, 2).setStyle(italicDottedCenterStyle);
        cells.merge(subRow, 1, 1, 2);
        cells.get(subRow, 1).setValue("(Ký, họ tên)");
        cells.get(subRow, 1).setStyle(italicDottedCenterStyle);

        cells.get(subRow, 3).setStyle(italicDottedCenterStyle);
        cells.get(subRow, 4).setStyle(italicDottedCenterStyle);
        cells.merge(subRow, 3, 1, 2);
        cells.get(subRow, 3).setValue("(Ký, họ tên, đóng dấu)");
        cells.get(subRow, 3).setStyle(italicDottedCenterStyle);
        sheet.getCells().setRowHeight(subRow, 20);

        // 4 dòng trống cho chữ ký (sigRow + 2 .. sigRow + 5 / dòng 41 đến 44) có viền chấm
        for (int r = sigRow + 2; r <= sigRow + 5; r++) {
            cells.get(r, 0).setStyle(dottedStyle);

            cells.get(r, 1).setStyle(dottedStyle);
            cells.get(r, 2).setStyle(dottedStyle);
            cells.merge(r, 1, 1, 2);

            cells.get(r, 3).setStyle(dottedStyle);
            cells.get(r, 4).setStyle(dottedStyle);
            cells.merge(r, 3, 1, 2);

            sheet.getCells().setRowHeight(r, 18);
        }
    }

    public static void createBalanceSheetHeaderAspose(com.aspose.cells.Workbook workbook,
                                                      Map<String, Object> headerData) throws Exception {
        com.aspose.cells.Worksheet sheet = workbook.getWorksheets().get(0);
        com.aspose.cells.Cells cells = sheet.getCells();

        // ======= STYLES =======
        com.aspose.cells.Style baseStyle = workbook.createStyle();
        baseStyle.getFont().setName("Times New Roman");

        com.aspose.cells.Style boldLeftStyle = workbook.createStyle();
        boldLeftStyle.copy(baseStyle);
        boldLeftStyle.getFont().setSize(11);
        boldLeftStyle.getFont().setBold(true);
        boldLeftStyle.setHorizontalAlignment(TextAlignmentType.LEFT);
        boldLeftStyle.setVerticalAlignment(TextAlignmentType.CENTER);

        com.aspose.cells.Style titleStyle = workbook.createStyle();
        titleStyle.copy(baseStyle);
        titleStyle.getFont().setSize(14);
        titleStyle.getFont().setBold(true);
        titleStyle.setHorizontalAlignment(TextAlignmentType.CENTER);
        titleStyle.setVerticalAlignment(TextAlignmentType.CENTER);

        com.aspose.cells.Style italicCenterStyle12 = workbook.createStyle();
        italicCenterStyle12.copy(baseStyle);
        italicCenterStyle12.getFont().setSize(12);
        italicCenterStyle12.getFont().setItalic(true);
        italicCenterStyle12.setHorizontalAlignment(TextAlignmentType.CENTER);
        italicCenterStyle12.setVerticalAlignment(TextAlignmentType.CENTER);

        com.aspose.cells.Style italicCenterStyle11 = workbook.createStyle();
        italicCenterStyle11.copy(baseStyle);
        italicCenterStyle11.getFont().setSize(11);
        italicCenterStyle11.getFont().setItalic(true);
        italicCenterStyle11.setHorizontalAlignment(TextAlignmentType.CENTER);
        italicCenterStyle11.setVerticalAlignment(TextAlignmentType.CENTER);

        com.aspose.cells.Style unitStyle = workbook.createStyle();
        unitStyle.copy(baseStyle);
        unitStyle.getFont().setSize(11);
        unitStyle.getFont().setItalic(true);
        unitStyle.setHorizontalAlignment(TextAlignmentType.RIGHT);
        unitStyle.setVerticalAlignment(TextAlignmentType.CENTER);

        // ======= CỘT TRÁI (Đơn vị báo cáo & Địa chỉ) =======
        String companyName = (String) headerData.getOrDefault("companyName", "");
        String companyAddress = (String) headerData.getOrDefault("companyAddress", "");
        if (StringUtils.isBlank(companyAddress)) {
            companyAddress = (String) headerData.getOrDefault("address", "");
        }

        cells.get(0, 0).setValue(StringUtils.isNotBlank(companyName)
                ? "Đơn vị báo cáo: " + companyName
                : "Đơn vị báo cáo:..........................");
        cells.get(0, 0).setStyle(boldLeftStyle);
        sheet.getCells().setRowHeight(0, 20);

        cells.get(1, 0).setValue(StringUtils.isNotBlank(companyAddress)
                ? "Địa chỉ: " + companyAddress
                : "Địa chỉ:..................................");
        cells.get(1, 0).setStyle(boldLeftStyle);
        sheet.getCells().setRowHeight(1, 20);

        // ======= MẪU SỐ (GÓC PHẢI TRÊN - KHUNG C1:E3, CĂN ĐÚNG MÉP PHẢI BẢNG CỘT E) =======
        int boxStartRow = 0;
        int boxStartCol = 2; // Cột C (index 2)
        int boxRowCount = 3; // Dòng 1, 2, 3 (index 0, 1, 2)
        int boxColCount = 3; // Cột C, D, E (index 2, 3, 4) -> mép phải trùng với mép phải cột E

        com.aspose.cells.Style boxStyle = workbook.createStyle();
        boxStyle.copy(baseStyle);
        boxStyle.getFont().setSize(10);
        boxStyle.setTextWrapped(true);
        boxStyle.setHorizontalAlignment(TextAlignmentType.CENTER);
        boxStyle.setVerticalAlignment(TextAlignmentType.CENTER);
        boxStyle.setBorder(BorderType.TOP_BORDER, CellBorderType.THIN, com.aspose.cells.Color.getBlack());
        boxStyle.setBorder(BorderType.BOTTOM_BORDER, CellBorderType.THIN, com.aspose.cells.Color.getBlack());
        boxStyle.setBorder(BorderType.LEFT_BORDER, CellBorderType.THIN, com.aspose.cells.Color.getBlack());
        boxStyle.setBorder(BorderType.RIGHT_BORDER, CellBorderType.THIN, com.aspose.cells.Color.getBlack());

        for (int r = boxStartRow; r < boxStartRow + boxRowCount; r++) {
            for (int c = boxStartCol; c < boxStartCol + boxColCount; c++) {
                cells.get(r, c).setStyle(boxStyle);
            }
        }

        cells.merge(boxStartRow, boxStartCol, boxRowCount, boxColCount);

        com.aspose.cells.Cell boxCell = cells.get(boxStartRow, boxStartCol);
        String formTitle = "Mẫu số B 01 - DN";
        String formDesc = "(Kèm theo Thông tư số 99/2025/TT-BTC ngày 27 tháng 10 năm 2025 của Bộ trưởng Bộ Tài chính)";
        String fullBoxText = formTitle + "\n" + formDesc;
        boxCell.setValue(fullBoxText);
        boxCell.setStyle(boxStyle);

        try {
            int titleLen = formTitle.length();
            if (boxCell.getStringValue().length() >= titleLen) {
                boxCell.characters(0, titleLen).getFont().setBold(true);
                boxCell.characters(0, titleLen).getFont().setSize(11);
            }
            int descLen = formDesc.length();
            if (boxCell.getStringValue().length() >= titleLen + 1 + descLen) {
                boxCell.characters(titleLen + 1, descLen).getFont().setItalic(true);
                boxCell.characters(titleLen + 1, descLen).getFont().setSize(10);
            }
        } catch (Exception ignored) {}

        sheet.getCells().setRowHeight(0, 20);
        sheet.getCells().setRowHeight(1, 20);
        sheet.getCells().setRowHeight(2, 20);

        // ======= TIÊU ĐỀ CHÍNH (DÒNG 4) - Căn giữa trên đúng 5 cột của bảng (A..E) =======
        cells.merge(3, 0, 1, 5);
        cells.get(3, 0).setValue("BÁO CÁO TÌNH HÌNH TÀI CHÍNH");
        cells.get(3, 0).setStyle(titleStyle);
        sheet.getCells().setRowHeight(3, 25);

        // ======= DÒNG KỲ BÁO CÁO (DÒNG 5) - Căn giữa trên đúng 5 cột của bảng (A..E) =======
        String toDate = (String) headerData.getOrDefault("toDate", "");
        String dateText = "Tại ngày .....tháng .....năm ......(1)";
        if (StringUtils.isNotBlank(toDate) && toDate.contains("/")) {
            String[] parts = toDate.split("/");
            if (parts.length == 3) {
                dateText = String.format("Tại ngày %s tháng %s năm %s (1)", parts[0].trim(), parts[1].trim(), parts[2].trim());
            }
        }
        cells.merge(4, 0, 1, 5);
        cells.get(4, 0).setValue(dateText);
        cells.get(4, 0).setStyle(italicCenterStyle12);
        sheet.getCells().setRowHeight(4, 20);

        // ======= GIẢ ĐỊNH HOẠT ĐỘNG LIÊN TỤC (DÒNG 6) - Căn giữa trên đúng 5 cột của bảng (A..E) =======
        cells.merge(5, 0, 1, 5);
        cells.get(5, 0).setValue("(Áp dụng cho doanh nghiệp đáp ứng giả định hoạt động liên tục)");
        cells.get(5, 0).setStyle(italicCenterStyle11);
        sheet.getCells().setRowHeight(5, 20);

        // ======= ĐƠN VỊ TÍNH (DÒNG 7) =======
        String currency = (String) headerData.getOrDefault("localCurrency", "");
        String unitText = StringUtils.isNotBlank(currency) ? "Đơn vị tính: " + currency : "Đơn vị tính:...........";
        cells.get(6, 4).setValue(unitText);
        cells.get(6, 4).setStyle(unitStyle);
        sheet.getCells().setRowHeight(6, 20);

        sheet.setGridlinesVisible(true);
    }

    public static void createBalanceSheetFooter(com.aspose.cells.Workbook workbook,
                                                Map<String, Object> footerData,
                                                int startRow) throws Exception {
        com.aspose.cells.Worksheet sheet = workbook.getWorksheets().get(0);
        com.aspose.cells.Cells cells = sheet.getCells();

        com.aspose.cells.Style baseStyle = workbook.createStyle();
        baseStyle.getFont().setName("Times New Roman");

        com.aspose.cells.Style boldCenterStyle = workbook.createStyle();
        boldCenterStyle.copy(baseStyle);
        boldCenterStyle.getFont().setSize(11);
        boldCenterStyle.getFont().setBold(true);
        boldCenterStyle.setHorizontalAlignment(TextAlignmentType.CENTER);
        boldCenterStyle.setVerticalAlignment(TextAlignmentType.CENTER);

        com.aspose.cells.Style italicCenterStyle = workbook.createStyle();
        italicCenterStyle.copy(baseStyle);
        italicCenterStyle.getFont().setSize(11);
        italicCenterStyle.getFont().setItalic(true);
        italicCenterStyle.setHorizontalAlignment(TextAlignmentType.CENTER);
        italicCenterStyle.setVerticalAlignment(TextAlignmentType.CENTER);

        com.aspose.cells.Style noteTitleStyle = workbook.createStyle();
        noteTitleStyle.copy(baseStyle);
        noteTitleStyle.getFont().setSize(11);
        noteTitleStyle.getFont().setBold(true);
        noteTitleStyle.getFont().setItalic(true);
        noteTitleStyle.setHorizontalAlignment(TextAlignmentType.LEFT);

        com.aspose.cells.Style noteContentStyle = workbook.createStyle();
        noteContentStyle.copy(baseStyle);
        noteContentStyle.getFont().setSize(10);
        noteContentStyle.getFont().setItalic(true);
        noteContentStyle.setHorizontalAlignment(TextAlignmentType.LEFT);

        int currentRow = startRow + 1; // 1 blank row after table data

        // DÒNG PHÊ DUYỆT (căn giữa trên khối ký người đại diện theo pháp luật - cột D & E: index 3 & 4)
        cells.merge(currentRow, 3, 1, 2);
        cells.get(currentRow, 3).setValue("Phê duyệt, ngày ..... tháng ..... năm .....");
        cells.get(currentRow, 3).setStyle(italicCenterStyle);
        sheet.getCells().setRowHeight(currentRow, 22);

        currentRow += 2; // Cách 1 dòng trống

        // 3 CỘT KÝ TÊN:
        // Cột A (0): NGƯỜI LẬP
        cells.get(currentRow, 0).setValue("NGƯỜI LẬP");
        cells.get(currentRow, 0).setStyle(boldCenterStyle);

        // Cột B-C (1-2): KẾ TOÁN TRƯỞNG
        cells.merge(currentRow, 1, 1, 2);
        cells.get(currentRow, 1).setValue("KẾ TOÁN TRƯỞNG");
        cells.get(currentRow, 1).setStyle(boldCenterStyle);

        // Cột D-E (3-4): NGƯỜI ĐẠI DIỆN THEO PHÁP LUẬT
        cells.merge(currentRow, 3, 1, 2);
        cells.get(currentRow, 3).setValue("NGƯỜI ĐẠI DIỆN THEO PHÁP LUẬT");
        cells.get(currentRow, 3).setStyle(boldCenterStyle);
        sheet.getCells().setRowHeight(currentRow, 22);

        // DÒNG (Ký, họ tên)
        int subRow = currentRow + 1;
        cells.get(subRow, 0).setValue("(Ký, họ tên)");
        cells.get(subRow, 0).setStyle(italicCenterStyle);

        cells.merge(subRow, 1, 1, 2);
        cells.get(subRow, 1).setValue("(Ký, họ tên)");
        cells.get(subRow, 1).setStyle(italicCenterStyle);

        cells.merge(subRow, 3, 1, 2);
        cells.get(subRow, 3).setValue("(Ký, họ tên, đóng dấu)");
        cells.get(subRow, 3).setStyle(italicCenterStyle);
        sheet.getCells().setRowHeight(subRow, 20);

        // KHOẢNG TRỐNG KÝ TÊN (khoảng 6 dòng trống)
        currentRow = subRow + 7;

        // PHẦN GHI CHÚ
        cells.get(currentRow, 0).setValue("Ghi chú:");
        cells.get(currentRow, 0).setStyle(noteTitleStyle);
        sheet.getCells().setRowHeight(currentRow, 18);
        currentRow++;

        cells.get(currentRow, 0).setValue("(1) Những chỉ tiêu không có số liệu được miễn trình bày nhưng không được đánh lại “Mã số” chỉ tiêu.");
        cells.get(currentRow, 0).setStyle(noteContentStyle);
        sheet.getCells().setRowHeight(currentRow, 18);
        currentRow++;

        cells.get(currentRow, 0).setValue("(2) Số liệu trong các chỉ tiêu có dấu (*) được ghi bằng số âm dưới hình thức ghi trong ngoặc đơn (...).");
        cells.get(currentRow, 0).setStyle(noteContentStyle);
        sheet.getCells().setRowHeight(currentRow, 18);
        currentRow++;

        cells.get(currentRow, 0).setValue("(3) Đối với doanh nghiệp có kỳ kế toán năm là năm dương lịch (X) thì “Số cuối năm” có thể ghi là “31.12.X”; “Số đầu năm” có thể ghi là “01.01.X”.");
        cells.get(currentRow, 0).setStyle(noteContentStyle);
        sheet.getCells().setRowHeight(currentRow, 18);
    }

    public static ResponseEntity<?> processExportData(MultipartFile file, Map<String, Object> listDataFieldsTemplate,
                                                      List<ExcelHeader> excelHeaders, List<ExcelRow> excelRows,
                                                      String type) throws Exception {
        InputStream inputStream = null;

        if (file != null && !file.isEmpty()) {
            try {
                inputStream = file.getInputStream();

                // XỬ LÝ FILE TEMPLATE CÓ SẴN (dùng Apache POI để replace placeholder)
                org.apache.poi.ss.usermodel.Workbook poiWorkbook = new XSSFWorkbook(inputStream);
                org.apache.poi.ss.usermodel.Sheet sheet = poiWorkbook.getSheetAt(0);

                for (org.apache.poi.ss.usermodel.Row row : sheet) {
                    for (org.apache.poi.ss.usermodel.Cell cell : row) {
                        if (cell.getCellType() == CellType.STRING) {
                            String cellValue = cell.getStringCellValue();
                            for (Map.Entry<String, Object> entry : listDataFieldsTemplate.entrySet()) {
                                String placeholder = "${" + entry.getKey() + "}";
                                if (cellValue.contains(placeholder)) {
                                    cellValue = cellValue.replace(placeholder,
                                            entry.getValue() != null ? entry.getValue().toString() : "");
                                }
                            }
                            cell.setCellValue(cellValue);
                        }
                    }
                }

                ByteArrayOutputStream updatedInputStream = new ByteArrayOutputStream();
                poiWorkbook.write(updatedInputStream);
                poiWorkbook.close();
                inputStream.close();
                inputStream = new ByteArrayInputStream(updatedInputStream.toByteArray());

            } catch (Exception e) {
                LOGGER.error(e.getMessage());
                inputStream = null;
            }
        }
        // TẠO EXCEL SHEET (phần này giữ nguyên như cũ)
        ExcelSheet excelSheet = new ExcelSheet();
        excelSheet.setName("Sheet1");
        excelSheet.setCode("Sheet1");
        Map<String, Object> styleExcelSheet = new HashMap<>();
        Map<String, Object> paperSetup = new HashMap<>();
        paperSetup.put("orientation", PageOrientationType.LANDSCAPE);
        paperSetup.put("paperSize", PaperSizeType.PAPER_A_4);
        styleExcelSheet.put("paperSetup", paperSetup);
        excelSheet.setStyle(styleExcelSheet);
        excelSheet.setHeaders(excelHeaders);
        excelSheet.setBody(excelRows);
        List<ExcelSheet> excelSheets = List.of(excelSheet);
        // EXPORT
        ExcelAccountingProcessor processor = new ExcelAccountingProcessor();
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
        HttpHeaders headers = new HttpHeaders();
        //headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        switch (type) {
            case FILE_PDF:
                processor.createTemplateToPdf(inputStream, excelSheets, byteArrayOutputStream);
                headers.setContentType(MediaType.APPLICATION_PDF);
                headers.setContentDisposition(ContentDisposition.attachment().filename("example.pdf").build());
                break;
            case FILE_EXCEL:
                processor.createTemplate(inputStream, excelSheets, byteArrayOutputStream, SaveFormat.XLSX);
                headers.setContentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
                headers.setContentDisposition(ContentDisposition.attachment().filename("example.xlsx").build());
                break;
            default:
                throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.type_not_found);
        }
        return new ResponseEntity<>(byteArrayOutputStream.toByteArray(), headers, HttpStatus.OK);
    }

    // THAY THẾ METHOD createReportFooter BẰNG CODE NÀY
    public static void createReportFooter(com.aspose.cells.Workbook workbook,
                                           Map<String, Object> footerData,
                                           int startRow) throws Exception {
        com.aspose.cells.Worksheet sheet = workbook.getWorksheets().get(0);
        com.aspose.cells.Cells cells = sheet.getCells();

        // ===== STYLE =====
        com.aspose.cells.Style normal = workbook.createStyle();
        normal.getFont().setName("Times New Roman");
        normal.getFont().setSize(11);
        normal.setHorizontalAlignment(com.aspose.cells.TextAlignmentType.CENTER);
        normal.setVerticalAlignment(com.aspose.cells.TextAlignmentType.CENTER);

        com.aspose.cells.Style bold = workbook.createStyle();
        bold.copy(normal);
        bold.getFont().setBold(true);

        com.aspose.cells.Style italicRight = workbook.createStyle();
        italicRight.copy(normal);
        italicRight.getFont().setItalic(true);
        italicRight.setHorizontalAlignment(com.aspose.cells.TextAlignmentType.RIGHT);

        int row = startRow + 2;

        // ===== CHIA 3 KHỐI KÝ TÊN THEO ĐÚNG BỀ RỘNG BẢNG DỮ LIỆU =====
        // (trước đây cột mốc bị hardcode 1/4/8 nên với bảng nhiều cột, khối ký bị dồn lệch về bên trái)
        int lastCol = Math.max(cells.getMaxDataColumn(), 8);
        int sectionWidth = (lastCol + 1) / 3;

        int colStartLeft = 0;
        int colStartMiddle = sectionWidth;
        int colStartRight = sectionWidth * 2;
        int colEndRight = lastCol;

        // ===== DÒNG NGÀY LẬP BÁO CÁO (căn phải, nằm ngay phía trên khối ký "Tổng giám đốc") =====
        String signDate = footerData.getOrDefault("signDate", "Ngày ... tháng ... năm ...").toString();

        cells.get(row, colStartRight).setValue("Ngày lập báo cáo: " + signDate);
        cells.merge(row, colStartRight, 1, colEndRight - colStartRight + 1);
        cells.get(row, colStartRight).setStyle(italicRight);

        // ===== 3 CỘT KÝ TÊN =====
        int signRow = row + 1;
        setFooterBlockValue(cells, signRow, colStartLeft, colStartMiddle - colStartLeft, "Người lập biểu", bold);
        setFooterBlockValue(cells, signRow, colStartMiddle, colStartRight - colStartMiddle, "Kế toán trưởng", bold);
        setFooterBlockValue(cells, signRow, colStartRight, colEndRight - colStartRight + 1, "Tổng giám đốc", bold);

        // ===== DÒNG GHI CHÚ =====
        int noteRow = row + 2;
        setFooterBlockValue(cells, noteRow, colStartLeft, colStartMiddle - colStartLeft, "(Ký, họ tên)", normal);
        setFooterBlockValue(cells, noteRow, colStartMiddle, colStartRight - colStartMiddle, "(Ký, họ tên)", normal);
        setFooterBlockValue(cells, noteRow, colStartRight, colEndRight - colStartRight + 1, "(Ký, họ tên, đóng dấu)", normal);

        // ===== CHỈNH KHOẢNG CÁCH =====
        sheet.getCells().setRowHeight(noteRow + 1, 35);
    }

    // Gán giá trị và merge đều cho 1 khối trong chân ký, để chữ luôn được căn giữa đúng khối cột của nó
    private static void setFooterBlockValue(com.aspose.cells.Cells cells, int row, int startCol, int width,
                                             String value, com.aspose.cells.Style style) {
        cells.get(row, startCol).setValue(value);
        if (width > 1) {
            cells.merge(row, startCol, 1, width);
        }
        cells.get(row, startCol).setStyle(style);
    }

    // THÊM METHOD NÀY VÀO CLASS ExcelUtils
    private static void createReportFooterV2(com.aspose.cells.Workbook workbook,
                                           Map<String, Object> footerData,
                                           int startRow) throws Exception {
        com.aspose.cells.Worksheet sheet = workbook.getWorksheets().get(0);
        com.aspose.cells.Cells cells = sheet.getCells();

        // Style cho text thường
        com.aspose.cells.Style normalStyle = workbook.createStyle();
        normalStyle.getFont().setName("Times New Roman");
        normalStyle.getFont().setSize(11);

        // Style cho text in đậm
        com.aspose.cells.Style boldStyle = workbook.createStyle();
        boldStyle.getFont().setName("Times New Roman");
        boldStyle.getFont().setSize(11);
        boldStyle.getFont().setBold(true);

        // Style cho text center
        com.aspose.cells.Style centerStyle = workbook.createStyle();
        centerStyle.getFont().setName("Times New Roman");
        centerStyle.getFont().setSize(11);
        centerStyle.setHorizontalAlignment(com.aspose.cells.TextAlignmentType.CENTER);

        int currentRow = startRow;

        // Row 1: Empty
        currentRow++;

        // Row 2: Dòng chữ ký (Người lập biểu, Kế toán trưởng, Giám đốc, Địa điểm + Ngày)
        com.aspose.cells.Cell nguoiLapCell = cells.get(currentRow, 1);
        nguoiLapCell.setValue("Người lập biểu");
        nguoiLapCell.setStyle(centerStyle);

        com.aspose.cells.Cell keToanCell = cells.get(currentRow, 2);
        keToanCell.setValue("Kế toán trưởng");
        keToanCell.setStyle(centerStyle);

        com.aspose.cells.Cell giamDocCell = cells.get(currentRow, 3);
        giamDocCell.setValue("Giám đốc");
        giamDocCell.setStyle(centerStyle);

        com.aspose.cells.Cell ngayThangCell = cells.get(currentRow, 4);
        String locationDate = footerData.getOrDefault("location", "Hà nội") + ", Ngày "
                + footerData.getOrDefault("signDate", "31 tháng 10 năm 2025");
        ngayThangCell.setValue(locationDate);
        ngayThangCell.setStyle(normalStyle);
        cells.merge(currentRow, 4, 1, 5); // Merge để text dài
        currentRow++;

        // Row 3: Empty (khoảng trống cho chữ ký)
        currentRow++;

        // Row 4: Ghi chú dưới chữ ký
        com.aspose.cells.Cell ghiChuNguoiLap = cells.get(currentRow, 1);
        ghiChuNguoiLap.setValue("(Ký, ghi rõ họ tên)");
        ghiChuNguoiLap.setStyle(centerStyle);

        com.aspose.cells.Cell ghiChuKeToan = cells.get(currentRow, 2);
        ghiChuKeToan.setValue("(Ký, ghi rõ họ tên)");
        ghiChuKeToan.setStyle(centerStyle);

        com.aspose.cells.Cell ghiChuGiamDoc = cells.get(currentRow, 3);
        ghiChuGiamDoc.setValue("(Ký, đóng dấu, ghi rõ họ tên)");
        ghiChuGiamDoc.setStyle(centerStyle);
        cells.merge(currentRow, 3, 1, 2); // Merge vì text dài hơn
    }


    public static ResponseEntity<?> processExportDataV2(MultipartFile file, Map<String, Object> listDataFieldsTemplate,
                                                      List<ExcelHeader> excelHeaders, List<ExcelRow> excelRows,
                                                      String type) throws Exception {
        InputStream inputStream = null;

        if (file != null && !file.isEmpty()) {
            try {
                inputStream = file.getInputStream();

                // XỬ LÝ FILE TEMPLATE CÓ SẴN (dùng Apache POI để replace placeholder)
                org.apache.poi.ss.usermodel.Workbook poiWorkbook = new XSSFWorkbook(inputStream);
                org.apache.poi.ss.usermodel.Sheet sheet = poiWorkbook.getSheetAt(0);

                for (org.apache.poi.ss.usermodel.Row row : sheet) {
                    for (org.apache.poi.ss.usermodel.Cell cell : row) {
                        if (cell.getCellType() == CellType.STRING) {
                            String cellValue = cell.getStringCellValue();
                            for (Map.Entry<String, Object> entry : listDataFieldsTemplate.entrySet()) {
                                String placeholder = "${" + entry.getKey() + "}";
                                if (cellValue.contains(placeholder)) {
                                    cellValue = cellValue.replace(placeholder,
                                            entry.getValue() != null ? entry.getValue().toString() : "");
                                }
                            }
                            cell.setCellValue(cellValue);
                        }
                    }
                }

                ByteArrayOutputStream updatedInputStream = new ByteArrayOutputStream();
                poiWorkbook.write(updatedInputStream);
                poiWorkbook.close();
                inputStream.close();
                inputStream = new ByteArrayInputStream(updatedInputStream.toByteArray());

            } catch (Exception e) {
                LOGGER.error(e.getMessage());
                inputStream = null;
            }
        }

        // NẾU KHÔNG CÓ FILE TEMPLATE -> TẠO MỚI BẰNG ASPOSE
        if (inputStream == null) {
            com.aspose.cells.Workbook asposeWorkbook = new com.aspose.cells.Workbook();

            // TẠO HEADER REPORT bằng Aspose
            if (Boolean.TRUE.equals(listDataFieldsTemplate.get("isBalanceSheet"))
                    || "BCTHTC".equals(listDataFieldsTemplate.get("reportCode"))) {
                createBalanceSheetHeaderAspose(asposeWorkbook, listDataFieldsTemplate);
            } else if ("BCLCTTTT".equals(listDataFieldsTemplate.get("reportCode"))
                    || "BCLCTTGT".equals(listDataFieldsTemplate.get("reportCode"))) {
                createCashFlowHeaderAspose(asposeWorkbook, listDataFieldsTemplate);
            } else if (Boolean.TRUE.equals(listDataFieldsTemplate.get("isIncomeStatement"))
                    || "BCKQHDKD".equals(listDataFieldsTemplate.get("reportCode"))) {
                createIncomeStatementHeaderAspose(asposeWorkbook, listDataFieldsTemplate);
            } else {
                createReportHeaderAspose(asposeWorkbook, listDataFieldsTemplate);
            }

            // Ghi ra ByteArrayOutputStream
            ByteArrayOutputStream tempOutputStream = new ByteArrayOutputStream();
            asposeWorkbook.save(tempOutputStream, com.aspose.cells.SaveFormat.XLSX);
            asposeWorkbook.dispose();

            // Chuyển thành InputStream
            inputStream = new ByteArrayInputStream(tempOutputStream.toByteArray());
        }

        // TẠO EXCEL SHEET (phần này giữ nguyên như cũ)
        ExcelSheet excelSheet = new ExcelSheet();
        excelSheet.setName("Sheet1");
        excelSheet.setCode("Sheet1");

        Map<String, Object> styleExcelSheet = new HashMap<>();
        Map<String, Object> paperSetup = new HashMap<>();
        paperSetup.put("orientation", PageOrientationType.LANDSCAPE);
        paperSetup.put("paperSize", PaperSizeType.PAPER_A_4);
        styleExcelSheet.put("paperSetup", paperSetup);

        excelSheet.setStyle(styleExcelSheet);
        excelSheet.setHeaders(excelHeaders);
        excelSheet.setBody(excelRows);

        List<ExcelSheet> excelSheets = List.of(excelSheet);

        // EXPORT
        ExcelAccountingProcessor processor = new ExcelAccountingProcessor();
        ByteArrayOutputStream tempDataOutputStream = new ByteArrayOutputStream();
        // Export data vào Excel trước (luôn là XLSX)
        processor.createTemplate(inputStream, excelSheets, tempDataOutputStream, SaveFormat.XLSX);

        // ===== THÊM FOOTER VÀO WORKBOOK =====
        com.aspose.cells.Workbook finalWorkbook = null;
        try {
            // Load workbook đã có data
            finalWorkbook = new com.aspose.cells.Workbook(
                    new ByteArrayInputStream(tempDataOutputStream.toByteArray())
            );

            // Tính startRow cho footer
            com.aspose.cells.Worksheet sheet = finalWorkbook.getWorksheets().get(0);
            int lastDataRow = sheet.getCells().getMaxDataRow();

            // Thêm footer
            if (Boolean.TRUE.equals(listDataFieldsTemplate.get("isBalanceSheet"))
                    || "BCTHTC".equals(listDataFieldsTemplate.get("reportCode"))) {
                createBalanceSheetFooter(finalWorkbook, listDataFieldsTemplate, lastDataRow + 1);
            } else if ("BCLCTTTT".equals(listDataFieldsTemplate.get("reportCode"))
                    || "BCLCTTGT".equals(listDataFieldsTemplate.get("reportCode"))) {
                createCashFlowFooter(finalWorkbook, listDataFieldsTemplate, lastDataRow);
            } else if (Boolean.TRUE.equals(listDataFieldsTemplate.get("isIncomeStatement"))
                    || "BCKQHDKD".equals(listDataFieldsTemplate.get("reportCode"))) {
                createIncomeStatementFooter(finalWorkbook, listDataFieldsTemplate, lastDataRow);
            } else {
                createReportFooter(finalWorkbook, listDataFieldsTemplate, lastDataRow + 1);
            }

        } catch (Exception e) {
            LOGGER.error("Error adding footer: " + e.getMessage());
            throw e;
        }
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);

        switch (type) {
            case FILE_PDF:
                PdfSaveOptions pdfOptions = new PdfSaveOptions();
                pdfOptions.setAllColumnsInOnePagePerSheet(true);
                for (int i = 0; i < finalWorkbook.getWorksheets().getCount(); i++) {
                    Worksheet ws = finalWorkbook.getWorksheets().get(i);
                    ws.autoFitRows(); // căn dòng theo text
                    ws.getPageSetup().setFitToPagesWide(1);
                    ws.getPageSetup().setFitToPagesTall(0);
                }
                finalWorkbook.save(byteArrayOutputStream, pdfOptions);
                headers.setContentDispositionFormData("attachment", "example.pdf");

//                processor.createTemplateToPdf(inputStream, excelSheets, byteArrayOutputStream);
//                headers.setContentDispositionFormData("attachment", "example.pdf");
                break;
            case FILE_EXCEL:
                finalWorkbook.save(byteArrayOutputStream, com.aspose.cells.SaveFormat.XLSX);
                headers.setContentDispositionFormData("attachment", "example.xlsx");
//
//                processor.createTemplate(inputStream, excelSheets, byteArrayOutputStream, SaveFormat.XLSX);
//                headers.setContentDispositionFormData("attachment", "example.xlsx");
                break;
            default:
                throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.type_not_found);
        }

        return new ResponseEntity<>(byteArrayOutputStream.toByteArray(), headers, HttpStatus.OK);
    }


    public static OutputStreamDTO processOutputStreamDTO(MultipartFile file, Map<String, Object> listDataFieldsTemplate,
                                                         List<ExcelHeader> excelHeaders, List<ExcelRow> excelRows,
                                                         String type, String fileName, int index) throws Exception {
        InputStream inputStream = null;
        if (file != null && !file.isEmpty()) {
            try {
                inputStream = file.getInputStream();
            } catch (Exception e) {
                LOGGER.error(e.getMessage());
            }
        }

        if (inputStream != null) {
            Workbook workbook = new XSSFWorkbook(inputStream);
            Sheet sheet = workbook.getSheetAt(0);
            for (Row row : sheet) {
                for (Cell cell : row) {
                    if (cell.getCellType() == CellType.STRING) {
                        String cellValue = cell.getStringCellValue();
                        for (Map.Entry<String, Object> entry : listDataFieldsTemplate.entrySet()) {
                            String placeholder = "${" + entry.getKey() + "}";
                            if (cellValue.contains(placeholder)) {
                                cellValue = cellValue.replace(placeholder, entry.getValue().toString());
                            }
                        }
                        cell.setCellValue(cellValue);
                    }
                }
            }

            // Ghi workbook đã cập nhật vào một ByteArrayOutputStream
            ByteArrayOutputStream updatedInputStream = new ByteArrayOutputStream();
            workbook.write(updatedInputStream);
            workbook.close();
            inputStream.close();

            // Đổi inputStream thành updatedInputStream
            inputStream = new ByteArrayInputStream(updatedInputStream.toByteArray());
        }

        // Tao format List ExcelSheet
        ExcelSheet excelSheet = new ExcelSheet();

        // Ten trung voi ten Sheet trong template hoac de trong
        excelSheet.setName("Sheet1");
        excelSheet.setCode("Sheet1");

        // Tao Style cho Sheet, cau hinh In
        Map<String, Object> styleExcelSheet = new HashMap<>();
        Map<String, Object> paperSetup = new HashMap<>();
        paperSetup.put("orientation", PageOrientationType.LANDSCAPE);
        paperSetup.put("paperSize", PaperSizeType.PAPER_A_4);
        styleExcelSheet.put("paperSetup", paperSetup);

        excelSheet.setStyle(styleExcelSheet);
        excelSheet.setHeaders(excelHeaders);
        excelSheet.setBody(excelRows);

        List<ExcelSheet> excelSheets = List.of(excelSheet);

        // Goi ham xu ly export
        ExcelAccountingProcessor processor = new ExcelAccountingProcessor();
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();

        String getFileName = ObjectUtils.defaultIfNull(fileName, "example");
        String textIndex = (index == -1 ? StringUtils.EMPTY : String.valueOf(index));
        getFileName = getFileName + (ObjectUtils.isNotEmpty(textIndex) ? "_" + textIndex : StringUtils.EMPTY);

        getFileName = switch (type) {
            case FILE_PDF -> {
                processor.createTemplateToPdf(inputStream, excelSheets, byteArrayOutputStream);
                yield getFileName + ".pdf";
            }
            case FILE_EXCEL -> {
                processor.createTemplate(inputStream, excelSheets, byteArrayOutputStream, SaveFormat.XLSX);
                yield getFileName + ".xlsx";
            }
            default -> throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.type_not_found);
        };

        OutputStreamDTO outputStreamDTO = new OutputStreamDTO();
        outputStreamDTO.setByteArrayOutputStream(byteArrayOutputStream);
        outputStreamDTO.setFileName(getFileName);

        return outputStreamDTO;
    }

    public static ResponseEntity<byte[]> processCreateFileZip(List<OutputStreamDTO> outputStreamDTOs, String fileName) {
        ByteArrayOutputStream zipOutputStream = new ByteArrayOutputStream();

        try (ZipArchiveOutputStream zipStream = new ZipArchiveOutputStream(zipOutputStream)) {
            for (OutputStreamDTO outputStreamDTO : outputStreamDTOs) {
                String fileNamePart = outputStreamDTO.getFileName();
                ByteArrayOutputStream fileOutputStream = outputStreamDTO.getByteArrayOutputStream();

                ZipArchiveEntry zipEntry = new ZipArchiveEntry(fileNamePart);
                zipStream.putArchiveEntry(zipEntry);
                zipStream.write(fileOutputStream.toByteArray());
                zipStream.closeArchiveEntry();
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        headers.setContentDispositionFormData("attachment", fileName + ".zip");

        return new ResponseEntity<>(zipOutputStream.toByteArray(), headers, HttpStatus.OK);
    }

    public static void setupExcelSheet(ExcelSheet excelSheet,
                                       List<ExcelHeader> excelHeaders,
                                       List<Map<String, Object>> listResult,
                                       Map<String, Object> styleAlign,
                                       String mergeColumnKey) {
        excelSheet.setHeaders(excelHeaders);
        excelSheet.setBody(
                listResult.stream().map(item -> {
                    List<String> fontStyles = ObjectUtils.isEmpty(item.get("fontStyle"))
                            ? List.of()
                            : Arrays.stream(MapUtils.getString(item, "fontStyle").split("\\s*,\\s*"))
                            .map(String::trim)
                            .toList();  // B, U, I

                    Integer mergeColumn = MapUtils.getInteger(item, "mergeColumn", 1);

                    Map<String, Object> style = Map.of(
                            "mergeColumn", mergeColumn,
                            "align", styleAlign,
                            "fontStyle", fontStyles
                    );

                    ExcelRow row = new ExcelRow();
                    row.setStyle(Map.of(mergeColumnKey, style));
                    row.setData(item);
                    return row;
                }).collect(Collectors.toList())
        );
    }

    public static Map<String, Object> customFontStyles(List<String> fontStyles, List<ExcelRowDTO> excelRowDTOs) {
        Map<String, Object> styleMap = new LinkedHashMap<>();
        if (ObjectUtils.isNotEmpty(excelRowDTOs)) {
            excelRowDTOs.forEach(row -> {
                Map<String, Object> customStyle = new HashMap<>();
                customStyle.put(Constants.ALIGN_KEY, row.getExcelStyleDTO().getAlign());
                if (ObjectUtils.isNotEmpty(fontStyles)) {
                    customStyle.put(Constants.FONT_STYLE_KEY, new ArrayList<>(fontStyles));
                }
                styleMap.put(row.getCode(), customStyle);
            });
        }

        return styleMap;
    }

    public static String getStateName(Integer value) {
        String name = StringUtils.EMPTY;
        if (ObjectUtils.isEmpty(value)) {
            return name;
        }
        switch (value) {
            case 1:
                name = MessageContext.getMessage("report.text.state.draft");
                break;
            case 2:
                name = MessageContext.getMessage("report.text.state.pending_approve");
                break;
            case 3:
                name = MessageContext.getMessage("report.text.state.approve");
                break;
            case 4:
                name = MessageContext.getMessage("report.text.state.refuse");
                break;
            default:
                break;
        }
        return name;
    }

    public static String getExchangeRateTypeName(Integer value) {
        String name = StringUtils.EMPTY;
        if (ObjectUtils.isEmpty(value)) {
            return name;
        }
        switch (value) {
            case 1:
                name = MessageContext.getMessage("report.text.exchange_rate.buy_in");
                break;
            case 2:
                name = MessageContext.getMessage("report.text.exchange_rate.sold");
                break;
            case 3:
                name = MessageContext.getMessage("report.text.exchange_rate.average");
                break;
            case 4:
                name = MessageContext.getMessage("report.text.exchange_rate.reference");
                break;
            default:
                break;
        }
        return name;
    }

    public static String getStatusName(Integer value) {
        String name = StringUtils.EMPTY;
        if (ObjectUtils.isEmpty(value)) {
            return name;
        }
        switch (value) {
            case 0:
                name = MessageContext.getMessage("report.text.status.inactive");
                break;
            case 1:
                name = MessageContext.getMessage("report.text.status.active");
                break;
            default:
                break;
        }
        return name;
    }

    public static String getStatusOffsettingName(Integer value) {
        String name = StringUtils.EMPTY;
        if (ObjectUtils.isEmpty(value)) {
            return name;
        }
        switch (value) {
            case 0:
                name = MessageContext.getMessage("report.text.status.offsetting.inactive");
                break;
            case 1:
                name = MessageContext.getMessage("report.text.status.offsetting.active");
                break;
            default:
                break;
        }
        return name;
    }

    public static String getStatusCancel(Integer value) {
        String name = StringUtils.EMPTY;
        if (ObjectUtils.isEmpty(value)) {
            return MessageContext.getMessage("report.text.document.normal");
        }
        switch (value) {
            case 0:
                name = MessageContext.getMessage("report.text.document.adjustment");
                break;
            case 1:
                name = MessageContext.getMessage("report.text.document.cancel");
                break;
            case 2:
                name = MessageContext.getMessage("report.text.document.cancelled");
                break;
            default:
                break;
        }
        return name;
    }

    public static String getStatusCancel(Integer value, Long editFormId) {
        String name = StringUtils.EMPTY;
        if (ObjectUtils.isEmpty(value)) {
            if (ObjectUtils.isNotEmpty(editFormId)) {
                return MessageContext.getMessage("report.text.document.adjustment");
            }
            return MessageContext.getMessage("report.text.document.normal");
        }
        switch (value) {
            case 0:
                name = MessageContext.getMessage("report.text.document.normal");
                break;
            case 1:
                name = MessageContext.getMessage("report.text.document.cancel");
                break;
            case 2:
                name = MessageContext.getMessage("report.text.document.cancelled");
                break;
            default:
                break;
        }
        return name;
    }

    public static String getClearingStatusName(Integer value) {
        // Trang thai can tru (-1: Tat ca; 0: Dong; 1: Mo)
        String name = StringUtils.EMPTY;
        if (ObjectUtils.isEmpty(value)) {
            return name;
        }
        name = switch (value) {
            case 0 -> MessageContext.getMessage("report.text.status.clearing.close");
            case 1 -> MessageContext.getMessage("report.text.status.clearing.open");
            default -> name;
        };
        return name;
    }

    public static String getRecordTypeName(Integer value) {
        // Hach toan (1: No; 2: Co)
        String name = StringUtils.EMPTY;
        if (ObjectUtils.isEmpty(value)) {
            return name;
        }
        name = switch (value) {
            case 1 -> MessageContext.getMessage("report.text.debt");
            case 2 -> MessageContext.getMessage("report.text.have");
            default -> name;
        };
        return name;
    }

    public static String getDebitStatusName(Integer value) {
        // Tinh trang no (1: No truoc han; 2: No den han; 3: No qua han)
        String name = StringUtils.EMPTY;
        if (ObjectUtils.isEmpty(value)) {
            return name;
        }
        name = switch (value) {
            case 1 -> MessageContext.getMessage("report.text.debt.early");
            case 2 -> MessageContext.getMessage("report.text.debt.due");
            case 3 -> MessageContext.getMessage("report.text.debt.overdue");
            default -> name;
        };
        return name;
    }

    public static String getExplain(String value) {
        String name = StringUtils.EMPTY;
        if (ObjectUtils.isEmpty(value)) {
            return name;
        }
        switch (value) {
            case "1":
                name = MessageContext.getMessage("report.text.explain.remainder.first_month");
                break;
            case "2":
                name = MessageContext.getMessage("report.text.explain.total_arising");
                break;
            case "3":
                name = MessageContext.getMessage("report.text.explain.remainder.last_month");
                break;
            default:
                break;
        }
        return name;
    }

    public static String getDateString(Instant date) {
        return ObjectUtils.isNotEmpty(date)
                ? DateTimeUtils.formatDate(date, DateTimeUtils.FORMAT_4)
                : null;
    }

}
