package com.xdp.erp.accounting.job.job;

//import com.xdp.erp.accounting.job.service.HistoryBackdateJobService;
import org.quartz.Job;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Instant;
//@Component
//public class HistoryBackdateJobClass implements Job {

//    @Autowired
//    HistoryBackdateJobService historyBackdateJobService;
//
//    @Override
//    public void execute(JobExecutionContext context) throws JobExecutionException {
//
//        System.out.println("Time now: " + Instant.now());
//        historyBackdateJobService.updateAccountHistory();
//
//
//    }
//}
