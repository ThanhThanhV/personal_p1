package com.xdp.erp.accounting.service;

import com.xdp.lib.tenant.TenantManager;
import jakarta.annotation.PreDestroy;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/** Dedicated to the two independent year calculations of the realtime balance sheet (P1). */
@Component
public class FinancialStatementParallelExecutor {
    private final TenantManager tenantManager;
    private final AtomicInteger threadNumber = new AtomicInteger();
    private final ThreadPoolExecutor executor = new ThreadPoolExecutor(
            2, 2, 0, TimeUnit.MILLISECONDS, new ArrayBlockingQueue<>(32), task -> {
                Thread thread = new Thread(task, "financial-statement-p1-" + threadNumber.incrementAndGet());
                thread.setDaemon(true);
                return thread;
            }, new ThreadPoolExecutor.AbortPolicy());

    public FinancialStatementParallelExecutor(TenantManager tenantManager) {
        this.tenantManager = tenantManager;
    }

    public <T> List<T> runPair(Callable<T> currentYear, Callable<T> previousYear) {
        try {
            if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
            // invokeAll waits for both years and cancels unfinished tasks on interruption/rejection.
            List<Future<T>> results = executor.invokeAll(List.of(withContext(currentYear), withContext(previousYear)));
            return List.of(results.get(0).get(), results.get(1).get());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Financial statement calculation interrupted", ex);
        } catch (ExecutionException ex) {
            if (ex.getCause() instanceof RuntimeException cause) throw cause;
            if (ex.getCause() instanceof Error cause) throw cause;
            throw new IllegalStateException("Financial statement calculation failed", ex.getCause());
        } catch (RejectedExecutionException ex) {
            throw new IllegalStateException("Financial statement workers are busy; please retry", ex);
        }
    }

    private <T> Callable<T> withContext(Callable<T> task) {
        // Routing is backed by a separate ThreadLocal. Request headers/MDC do not select the DB.
        // Capture the resolved tenant key, as ns-lib's TenantAsync does, without resolving cid again.
        ThreadLocal<String> tenantContext = tenantManager.getCurrentTenant();
        String tenant = tenantContext.get();
        RequestAttributes request = RequestContextHolder.getRequestAttributes();
        Map<String, String> logging = MDC.getCopyOfContextMap();
        return () -> {
            try {
                if (tenant != null) tenantContext.set(tenant);
                else tenantContext.remove();
                if (request != null) RequestContextHolder.setRequestAttributes(request);
                if (logging != null) MDC.setContextMap(logging);
                // Repositories obtain their own persistence context; never share the caller's transaction.
                return task.call();
            } finally {
                tenantContext.remove();
                RequestContextHolder.resetRequestAttributes();
                MDC.clear();
            }
        };
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdown();
    }
}
