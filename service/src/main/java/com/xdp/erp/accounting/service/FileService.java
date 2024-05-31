package com.xdp.erp.accounting.service;

import com.aspose.cells.*;
import com.xdp.erp.accounting.process.ExcelAccountingProcessor;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.process.ExcelSheet;
import lombok.extern.log4j.Log4j2;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@Transactional
@Log4j2
public class FileService {

    public ResponseEntity<byte[]> test(MultipartFile multipartFile) throws Exception {
        ExcelAccountingProcessor processor = new ExcelAccountingProcessor();
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
        ExcelSheet excelSheet = new ExcelSheet();
        excelSheet.setName("Sheet1");
        excelSheet.setCode("Sheet1");
        Map<String, Object> mapNameHeader = new HashMap<>();
        mapNameHeader.put("code", "Mã Code");
        mapNameHeader.put("name", "Tên Name");
        mapNameHeader.put("cha", "cha");

        excelSheet.setHeaders(mapNameHeader.keySet().stream().map(k -> {
            ExcelHeader excelHeader = new ExcelHeader();
            excelHeader.setCode(k);
            if(k.equals("cha")){
                Map<String,Object> mapChild = new HashMap<>();
                mapChild.put("class", "Lớp Class");
                mapChild.put("status", "Trạng thái Status");
                excelHeader.setChildren(mapChild.keySet().stream().map(c -> {
                    ExcelHeader excelHeaderChild = new ExcelHeader();
                    excelHeaderChild.setCode(c);
                    excelHeaderChild.setName(mapChild.get(c).toString());
                    return excelHeaderChild;
                }).collect(Collectors.toList()));
            }
            excelHeader.setName(mapNameHeader.get(k).toString());
            return excelHeader;
        }).collect(Collectors.toList()));

        // Tạo List Data
        List<Map<String, Object>> listData = new ArrayList<>();

        // Tạo dữ liệu mẫu
        Map<String, Object> data1 = new HashMap<>();
        data1.put("code", "001");
        data1.put("name", "Nguyen Van A");
        data1.put("class", "12A1");
        data1.put("status", "Active");

        Map<String, Object> data2 = new HashMap<>();
        data2.put("code", "002");
        data2.put("name", "Tran Thi B");
        data2.put("class", "11B2");
        data2.put("status", "Inactive");

        Map<String, Object> data3 = new HashMap<>();
        data3.put("code", "003");
        data3.put("class", "10C3");
        data3.put("status", "Active");
        Map<String,Object> style = new HashMap<>();
        Map<String,Object> styleCode = new HashMap<>();
        styleCode.put("mergeColumn","2");
//        styleCode.put("mergeRow","2");
        style.put("code",styleCode);
        ExcelRow excelRow3 = new ExcelRow();
        excelRow3.setData(data3);
        excelRow3.setStyle(style);
        // Thêm dữ liệu vào List
        listData.add(data1);
        listData.add(data2);
//        listData.add(data3);
        excelSheet.setBody(listData.stream().map(d -> {
            ExcelRow excelRow = new ExcelRow();
            excelRow.setData(d);
            return excelRow;
        }).collect(Collectors.toList()));
        excelSheet.getBody().add(excelRow3);
        Map<String,Object> styleExcelSheet = new HashMap<>();
        Map<String,Object> paperSetup = new HashMap<>();
        paperSetup.put("orientation",PageOrientationType.LANDSCAPE);
        styleExcelSheet.put("paperSetup",paperSetup);
        excelSheet.setStyle(styleExcelSheet);

        Map<String,Object> propsSheet = new HashMap<>();
        Map<String,Object> props = new HashMap<>();
        props.put("nguoi_lap_bieu","Nguyễn Văn A");
        props.put("ke_toan_truong","Nguyên Văn B");
        props.put("giam_doc","Nguyễn Văn C");
        propsSheet.put("props",props);
        excelSheet.setProps(propsSheet);
        processor.createTemplateToPdf(multipartFile.getInputStream(), List.of(excelSheet), byteArrayOutputStream);
//
//        Workbook workbook = new Workbook(multipartFile.getInputStream());
//        PageSetup pageSetup = workbook.getWorksheets().get(0).getPageSetup();
//        pageSetup.setOrientation(PageOrientationType.LANDSCAPE);// Thiết lập in ngang cho trang PDF
//        pageSetup.setPaperSize(PaperSizeType.PAPER_A_4);
//        PageSetup pageSetup1 = workbook.getWorksheets().get(1).getPageSetup();
//        pageSetup1.setOrientation(PageOrientationType.LANDSCAPE);// Thiết lập in ngang cho trang PDF
//        pageSetup1.setPaperSize(PaperSizeType.PAPER_A_4);

//        // Đường dẫn để lưu tệp PDF
//        //String pdfFilePath = "C:\\Users\\hieut\\OneDrive\\Máy tính\\example.pdf";
//
//        // Tùy chọn chuyển đổi (có thể tùy chỉnh thêm nếu cần)
//        PdfSaveOptions saveOptions = new PdfSaveOptions();
//        //saveOptions.setOnePagePerSheet(true); // Mỗi sheet là một trang PDF
//        saveOptions.setCompliance(PdfCompliance.PDF_A_1_B); // Thiết lập tùy chọn compliance nếu cần
//        saveOptions.setAllColumnsInOnePagePerSheet(true);
//        // Chuyển đổi sang PDF và lưu tệp trên desktop
//        // Đọc dữ liệu từ tệp PDF vào một mảng byte[]
//        File tempPdfFile = File.createTempFile("output", ".pdf");
//        workbook.save(tempPdfFile.getAbsolutePath(), saveOptions);
//        FileInputStream inputStream = new FileInputStream(tempPdfFile);
//        byte[] pdfBytes = StreamUtils.copyToByteArray(inputStream);
        // Đóng và xóa tệp tạm thời
//        inputStream.close();
//        tempPdfFile.delete();
//        System.out.println("Chuyển đổi thành công từ Excel sang PDF và lưu trên desktop!");
//         Trả về tệp PDF dưới dạng ResponseEntity
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDispositionFormData("attachment", "example.pdf");
        return new ResponseEntity<>(byteArrayOutputStream.toByteArray(), headers, HttpStatus.OK);
    }


}
