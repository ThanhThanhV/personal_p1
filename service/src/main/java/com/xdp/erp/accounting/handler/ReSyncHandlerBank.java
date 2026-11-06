package com.xdp.erp.accounting.handler;

// Tắt luồng tự tạo treasury_payment khi ngân hàng đổ dữ liệu về: người dùng liên kết thủ công từ pool bidv_balance_transaction.
// Muốn bật lại: bỏ comment class này, phần khai báo trong RySyncFactory và gửi lại event BANK-SYNC trong BidvH2hBalanceService.

// import tools.jackson.databind.ObjectMapper;
// import com.xdp.erp.accounting.new_feature.dto.TreasuryPaymentDTO;
// import com.xdp.erp.accounting.new_feature.model.TreasuryPayment;
// import com.xdp.erp.accounting.new_feature.service.TreasuryPaymentService;
// import com.xdp.erp.accounting.service.GlTransHeaderService;
// import com.xdp.erp.accounting.share.dto.bank.BidvTransactionDTO;
// import com.xdp.kafka.dto.EventRequest;
// import com.xdp.kafka.handler.AbstractHandler;
// import lombok.RequiredArgsConstructor;
// import lombok.extern.slf4j.Slf4j;
// import org.springframework.beans.factory.annotation.Autowired;
// import org.springframework.stereotype.Service;

// import java.time.Instant;
// import java.time.LocalDateTime;
// import java.time.ZoneId;
// import java.time.format.DateTimeFormatter;
// import java.util.List;
// import java.util.Map;
// import java.util.Objects;
// import java.util.stream.Collectors;

// @Service
// @RequiredArgsConstructor
// @Slf4j
// public class ReSyncHandlerBank extends AbstractHandler<Map<String, Object>> {
//     private static String TYPE = "BANK-SYNC";
//     private final GlTransHeaderService glTransHeaderService;
//     private final TreasuryPaymentService treasuryPaymentService;

//     @Override
//     public String getType() {
//         return TYPE;
//     }

//     @Autowired
//     private ObjectMapper objectMapper;

//     @Override
//     public Object process(EventRequest<Map<String, Object>> request) {
//         try {
//             Map<String, Object> mapper = request.getPayload();
//             if (mapper == null || mapper.get("transactions") == null) {
//                 log.warn("Empty payload received for event: {} ", getType());
//                 return null;
//             }
//             List<BidvTransactionDTO> transactionDTOList = objectMapper.convertValue(mapper.get("transactions"), objectMapper.getTypeFactory().constructCollectionType(List.class, BidvTransactionDTO.class));
//             String event = mapper.get("event") != null ? mapper.get("event").toString() : "BIDV";
//             String uid = mapper.get("uid") != null ? mapper.get("uid").toString() : "system";
//             Long cid = mapper.get("companyId") != null ? Long.parseLong(mapper.get("companyId").toString()) : null;
//             if (event != null) {
//                 log.info("ReSyncHandler processing data: {} ", event);
//                 switch (event) {
//                     case "BIDV":
//                         handleTreasuryReSync(cid, uid, transactionDTOList);
//                         break;
//                     default:
//                         log.info("No handler for event: {} ", event);

//                 }
//             }
//         } catch (Exception ex) {
//             log.error("error: ", ex);
//         }
//         return null;
//     }

//     public void handleTreasuryReSync(Long companyId, String uid, List<BidvTransactionDTO> bidvTransactionDTOS) {
//         List<TreasuryPaymentDTO> createTreasuryPayment = bidvTransactionDTOS.stream().map(x -> {
//             TreasuryPaymentDTO dto = new TreasuryPaymentDTO();
//             dto.setDescription(x.getRemark());
//             dto.setTreasuryType(
//                     x.getDorc() != null && Objects.equals(x.getDorc(), "D")
//                             ? 2
//                             : 1
//             );
//             Instant transactionTime =
//                     parseBidvTransactionTime(x.getTransDate(), x.getTransTime());
//             dto.setPostingDate(transactionTime);
//             return dto;
//         }).collect(Collectors.toList());
//         treasuryPaymentService.syncCreate(companyId, uid, createTreasuryPayment);
//     }

//     public static Instant parseBidvTransactionTime(String transDate, String transTime) {
//         if (transDate == null || transDate.isBlank()) {
//             return null;
//         }

//         try {
//             String time = (transTime == null || transTime.isBlank())
//                     ? "000000"
//                     : transTime;

//             DateTimeFormatter formatter =
//                     DateTimeFormatter.ofPattern("ddMMyyHHmmss");

//             LocalDateTime localDateTime =
//                     LocalDateTime.parse(transDate + time, formatter);

//             return localDateTime
//                     .atZone(ZoneId.of("Asia/Ho_Chi_Minh"))
//                     .toInstant();
//         } catch (Exception e) {
//             return null;
//         }
//     }
// }
