package com.xdp.erp.accounting.api;

import com.xdp.erp.accounting.service.FileService;
import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.policy.utils.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.Map;

import static com.xdp.erp.accounting.utils.SqlUtil.processSearchString;
@RestController
@RequestMapping("file")
public class FileApi {

    @Autowired
    FileService fileService;

    @PostMapping("/test")
    @ActionMapping(action = Permission.VIEW)
    protected ResponseEntity search(
            @RequestParam(value = "attachment")MultipartFile multipartFile
            ) {
        try {
            return fileService.test(multipartFile);
        } catch (Exception ex) {
            return ResponseUtils.handlerException(ex);
        }
    }
}
