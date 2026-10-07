package com.xdp.erp.accounting.job.job;

import com.xdp.erp.accounting.job.service.OffsettingAccountHistoryJobService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Date;

/**
 * Backfill Job — tổng hợp lại dữ liệu vào offsetting_account_history.
 * Gồm 2 hàm, mỗi hàm xử lý theo phạm vi khác nhau.
 *
 * CÁCH DÙNG:
 *   Bỏ comment @Scheduled của hàm muốn chạy → restart service → chạy xong thì comment lại.
 *   Hoặc gọi thẳng service method từ một API endpoint thủ công.
 *
 * Cơ chế upsert (SET, không cộng dồn) → an toàn khi chạy lại nhiều lần.
 */
@Slf4j
@Component
public class OffsettingHistoryBackfillJobClass {
}
