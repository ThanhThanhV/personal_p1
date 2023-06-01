package com.xdp.erp.accounting.job.trigger;

import org.quartz.CronScheduleBuilder;
import org.quartz.JobDetail;
import org.quartz.Trigger;
import org.quartz.TriggerBuilder;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class HistoryBackdateTriggerClass {

//    @Bean(name = "historyBackdateTrigger")
//    public Trigger periodTrigger(@Qualifier("historyBackdateJob") JobDetail jobDetail) {
//
//        try {
//
//            String time = "0 0 0 * * ? *";
////            String time = "0 0/5 14 * * ?";
//
//            return TriggerBuilder.newTrigger().forJob(jobDetail)
//                    .withIdentity("RUN_HISTORY_BACKDATE", "HISTORY_BACKDATE_JOB")
//                    .withDescription("historyBackdateTrigger")
//                    .startNow()
//                    .withSchedule(CronScheduleBuilder.cronSchedule(time))
//                    .build();
//        } catch (Exception ex) {
//            System.out.println("Error trigger:" + ex);
//            return null;
//        }
//
//
//    }

}
