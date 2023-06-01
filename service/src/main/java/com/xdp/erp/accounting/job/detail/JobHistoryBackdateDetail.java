package com.xdp.erp.accounting.job.detail;

//import com.xdp.erp.accounting.job.job.HistoryBackdateJobClass;
import org.quartz.JobBuilder;
import org.quartz.JobDetail;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

//@Configuration
//public class JobHistoryBackdateDetail {
//    @Bean(name = "historyBackdateJob")
//    public JobDetail jobPeriodDetail() {
//        return JobBuilder.newJob().ofType(HistoryBackdateJobClass.class)
//                .withIdentity("RUN_HISTORY_BACKDATE", "HISTORY_BACKDATE_JOB")
//                .withDescription("Synchronize account history backdate")
//                .storeDurably(true)
//                .build();
//    }
//}
