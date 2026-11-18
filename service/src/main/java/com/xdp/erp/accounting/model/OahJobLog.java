package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.XDPBasePersistModel;
import com.xdp.lib.annotation.IdSnowflake;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.util.Date;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "oah_job_log")
@EqualsAndHashCode(callSuper = false)
public class OahJobLog extends XDPBasePersistModel<Long> {

    public static final String ACTION_COMPUTE  = "COMPUTE";
    public static final String ACTION_ROLLBACK = "ROLLBACK";

    public static final String STATUS_PROCESSING = "PROCESSING";
    public static final String STATUS_SUCCESS    = "SUCCESS";
    public static final String STATUS_FAILED     = "FAILED";

    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;

    @Column
    private Long periodId;

    @Column
    private Long fiscalYearId;

    /** COMPUTE | ROLLBACK */
    @Column(length = 20)
    private String actionType;

    /** PROCESSING | SUCCESS | FAILED */
    @Column(length = 20)
    private String jobStatus;

    /** Source GL header for realtime COMPUTE or ROLLBACK; null for period-wide jobs/backfills. */
    @Column
    private Long transHeaderId;

    /** Nullable — message lỗi khi jobStatus = FAILED */
    @Column(length = 2000)
    private String errorMessage;

    /** Nullable — thời điểm kết thúc xử lý */
    @Column
    private Date finishedAt;
}
