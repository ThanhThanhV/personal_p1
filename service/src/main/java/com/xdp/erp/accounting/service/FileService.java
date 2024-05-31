package com.xdp.erp.accounting.service;

import com.aspose.cells.*;
import com.xdp.document.converter.ExcelProcessor;
import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StreamUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

@Service
@Transactional
@Log4j2
public class FileService {

    public ResponseEntity<byte[]> test(MultipartFile multipartFile) throws Exception {
        Workbook workbook = new Workbook(multipartFile.getInputStream());
        PageSetup pageSetup = workbook.getWorksheets().get(0).getPageSetup();
        pageSetup.setOrientation(PageOrientationType.LANDSCAPE);// Thiết lập in ngang cho trang PDF
        pageSetup.setPaperSize(PaperSizeType.PAPER_A_4);
        PageSetup pageSetup1 = workbook.getWorksheets().get(1).getPageSetup();
        pageSetup1.setOrientation(PageOrientationType.LANDSCAPE);// Thiết lập in ngang cho trang PDF
        pageSetup1.setPaperSize(PaperSizeType.PAPER_A_4);
        // Đường dẫn để lưu tệp PDF
        //String pdfFilePath = "C:\\Users\\hieut\\OneDrive\\Máy tính\\example.pdf";

        // Tùy chọn chuyển đổi (có thể tùy chỉnh thêm nếu cần)
        PdfSaveOptions saveOptions = new PdfSaveOptions();
        //saveOptions.setOnePagePerSheet(true); // Mỗi sheet là một trang PDF
        saveOptions.setCompliance(PdfCompliance.PDF_A_1_B); // Thiết lập tùy chọn compliance nếu cần
        saveOptions.setAllColumnsInOnePagePerSheet(true);
        // Chuyển đổi sang PDF và lưu tệp trên desktop
        // Đọc dữ liệu từ tệp PDF vào một mảng byte[]
        File tempPdfFile = File.createTempFile("output", ".pdf");
        workbook.save(tempPdfFile.getAbsolutePath(), saveOptions);
        FileInputStream inputStream = new FileInputStream(tempPdfFile);
        byte[] pdfBytes = StreamUtils.copyToByteArray(inputStream);
        // Đóng và xóa tệp tạm thời
        inputStream.close();
        tempPdfFile.delete();
        //System.out.println("Chuyển đổi thành công từ Excel sang PDF và lưu trên desktop!");
        // Trả về tệp PDF dưới dạng ResponseEntity
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDispositionFormData("attachment", "example.pdf");
        return new ResponseEntity<>(pdfBytes, headers, HttpStatus.OK);
    }


}
