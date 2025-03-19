package com.xdp.erp.accounting;

import com.aspose.cells.*;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.process.ExcelSheet;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class ExcelExportExample {
    public static void main(String[] args) throws Exception {
        Workbook workbook = new Workbook();
        Worksheet worksheet = workbook.getWorksheets().get(0);

        // Tạo ExcelSheet
        ExcelSheet excelSheet = new ExcelSheet();
        excelSheet.setCode("S01");
        excelSheet.setName("Sheet 1");

        // Tạo danh sách tiêu đề (Hỗ trợ Parent-Child)
        ExcelHeader categoryHeader = new ExcelHeader("Category", "Category", "dropdown");
        ExcelHeader statusHeader = new ExcelHeader("Status", "Status", "dropdown");
        ExcelHeader nameHeader = new ExcelHeader("Name", "Name", "text");
        ExcelHeader roleHeader = new ExcelHeader("Role", "Role", "dropdown");

        excelSheet.setHeaders(Arrays.asList(categoryHeader, statusHeader, nameHeader, roleHeader));

        // Tạo danh sách ExcelRow
        List<ExcelRow> rows = new ArrayList<>();

        // Row 1
        ExcelRow row1 = new ExcelRow();
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("Category", Arrays.asList("Option 1", "Option 2", "Option 3"));
        map.put("Status", Arrays.asList("Active", "Inactive", "Pending"));
        map.put("Name", "John Doe");
        map.put("Role", Arrays.asList("Admin", "User", "Guest"));
        row1.setData(map);
        rows.add(row1);

        // Row 2
        ExcelRow row2 = new ExcelRow();
        Map<String, Object> map1 = new LinkedHashMap<>();
        map1.put("Category", "Food");
        map1.put("Status", "Active");
        map1.put("Name", "Jane Doe");
        map1.put("Role", Arrays.asList("Manager", "Staff", "Intern"));
        row2.setData(map1);
        rows.add(row2);

        excelSheet.setBody(rows);

        // Ánh xạ tiêu đề cột
        Map<String, Integer> columnMap = new HashMap<>();
        for (int i = 0; i < excelSheet.getHeaders().size(); i++) {
            ExcelHeader header = excelSheet.getHeaders().get(i);
            worksheet.getCells().get(0, i).putValue(header.getName()); // Ghi tiêu đề vào hàng đầu tiên
            columnMap.put(header.getCode(), i); // Lưu vị trí cột
        }

        // Xử lý dữ liệu từ body
        ValidationCollection validations = worksheet.getValidations();
        int rowIndex = 1; // Bắt đầu từ hàng 2

        for (ExcelRow excelRow : excelSheet.getBody()) {
            for (ExcelHeader header : excelSheet.getHeaders()) {
                String key = header.getCode();
                Object value = excelRow.getData().get(key);
                int colIndex = columnMap.get(key);

                if ("dropdown".equalsIgnoreCase(header.getTypeValue()) && value instanceof List) {
                    // Nếu là dropdown, tạo danh sách
                    List<String> dropDownList = (List<String>) value;
                    int index = validations.add();
                    Validation validation = validations.get(index);
                    validation.setType(ValidationType.LIST);
                    validation.setFormula1("\"" + String.join(",", dropDownList) + "\"");

                    // Áp dụng vào ô hiện tại
                    CellArea area = new CellArea();
                    area.StartRow = rowIndex;
                    area.EndRow = rowIndex + 100;
                    area.StartColumn = colIndex;
                    area.EndColumn = colIndex;
                    validation.addArea(area);
                } else {
                    // Nếu không phải dropdown, ghi trực tiếp giá trị
                    if (value != null) {
                        worksheet.getCells().get(rowIndex, colIndex).putValue(value.toString());
                    }
                }
            }
            rowIndex++;
        }

        // Lưu file
        String filePath = "ExcelWithDropDown.xlsx";
        workbook.save(filePath);

        System.out.println("File đã được tạo: " + filePath);
    }

}
