package com.xdp.erp.accounting.job.scheduler;

import org.quartz.*;
import org.quartz.impl.StdSchedulerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.DependsOn;

@Configuration
public class HistoryBackdateScheduler {

//    private final Trigger trigger;
//
//    private final JobDetail jobDetail;
//
//    public HistoryBackdateScheduler(@Qualifier("historyBackdateJob") JobDetail jobDetail, @Qualifier("historyBackdateTrigger") Trigger trigger ) {
//        this.trigger = trigger;
//        this.jobDetail = jobDetail;
//    }
//
//    @DependsOn({"historyBackdateJob", "historyBackdateTrigger"})
//    public void periodScheduler(Trigger trigger, JobDetail jobDetail) {
//
//        SchedulerFactory schedulerFactory = new StdSchedulerFactory();
//
//        try {
//            Scheduler scheduler = schedulerFactory.getScheduler();
//
//            scheduler.scheduleJob(jobDetail, trigger);
//            scheduler.start();
//
//        } catch (SchedulerException e) {
//            throw new RuntimeException(e);
//        }
//    }

}
