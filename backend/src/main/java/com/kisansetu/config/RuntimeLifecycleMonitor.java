package com.kisansetu.config;

import com.kisansetu.service.DataGovMarketSyncService;
import com.kisansetu.service.MarketService;
import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import javax.sql.DataSource;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.MemoryUsage;
import java.sql.Connection;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Runtime diagnostics, uncaught exception guard, memory/GC heartbeat, and
 * clean context/JVM shutdown monitor so unexpected termination reasons are
 * always observable in backend logs and secured Admin diagnostics endpoints.
 */
@Component
public class RuntimeLifecycleMonitor {

    private static final Logger log = LoggerFactory.getLogger(RuntimeLifecycleMonitor.class);

    private final long startupTimeMs = System.currentTimeMillis();
    private volatile boolean contextClosedLogged = false;
    private volatile Thread shutdownHookThread;

    @Autowired(required = false)
    private DataSource dataSource;

    @Autowired(required = false)
    private DataGovMarketSyncService dataGovMarketSyncService;

    @PostConstruct
    public void registerRuntimeMonitors() {
        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) ->
                log.error("Uncaught exception on thread [{}]: {}",
                        thread != null ? thread.getName() : "unknown",
                        throwable != null ? throwable.getMessage() : "unknown",
                        throwable));

        shutdownHookThread = new Thread(() -> {
            // Give SpringApplicationShutdownHook a brief window so normal graceful closes set contextClosedLogged first
            for (int i = 0; i < 8 && !contextClosedLogged; i++) {
                try {
                    Thread.sleep(100L);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
            long uptimeSec = Math.max(0L, (System.currentTimeMillis() - startupTimeMs) / 1000L);
            String origin = contextClosedLogged
                    ? "Spring Context Closed / Graceful Signal"
                    : "OS Signal / External JVM Termination (SIGTERM/CTRL_CLOSE)";
            log.warn("KisanSetu JVM shutdown hook triggered (origin={}, uptime={}s, {}).",
                    origin, uptimeSec, formatHeapSummary());
        }, "kisansetu-shutdown-hook");
        try {
            Runtime.getRuntime().addShutdownHook(shutdownHookThread);
        } catch (IllegalStateException ignored) {
            // Shutdown already in progress
        }
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        String dbOk = checkDatabaseStatus();
        String arch = System.getProperty("os.arch", "unknown");
        String jvmName = System.getProperty("java.vm.name", "unknown");
        String javaVer = System.getProperty("java.version", "unknown");
        String pid = ManagementFactory.getRuntimeMXBean().getName();
        log.info("Runtime Diagnostics Ready [proc={}, java={} ({} {}), db={}, {}, {}]",
                pid, javaVer, jvmName, arch, dbOk, formatPoolSummary(), formatHeapSummary());
    }

    @EventListener(ContextClosedEvent.class)
    public void onContextClosed() {
        contextClosedLogged = true;
        long uptimeSec = Math.max(0L, (System.currentTimeMillis() - startupTimeMs) / 1000L);
        log.info("Spring ApplicationContext closing cleanly (uptime={}s, ogdSyncActive={}, analysisCacheEntries={}, {}, {}).",
                uptimeSec,
                dataGovMarketSyncService != null && dataGovMarketSyncService.isSyncInProgress(),
                MarketService.getAnalysisCacheSize(),
                formatPoolSummary(),
                formatHeapSummary());
    }

    @Scheduled(fixedDelayString = "${kisansetu.diagnostics.heartbeat-ms:900000}",
               initialDelayString = "${kisansetu.diagnostics.heartbeat-ms:900000}")
    public void logPeriodicHealthHeartbeat() {
        long uptimeMin = Math.max(0L, (System.currentTimeMillis() - startupTimeMs) / 60000L);
        log.info("Runtime Heartbeat [uptime={}m, db={}, ogdSyncActive={}, analysisCacheEntries={}, {}, {}]",
                uptimeMin,
                checkDatabaseStatus(),
                dataGovMarketSyncService != null && dataGovMarketSyncService.isSyncInProgress(),
                MarketService.getAnalysisCacheSize(),
                formatPoolSummary(),
                formatHeapSummary());
    }

    public Map<String, Object> getRuntimeDiagnostics() {
        MemoryMXBean memBean = ManagementFactory.getMemoryMXBean();
        MemoryUsage heap = memBean.getHeapMemoryUsage();
        long gcCount = 0L;
        long gcTimeMs = 0L;
        for (GarbageCollectorMXBean gc : ManagementFactory.getGarbageCollectorMXBeans()) {
            if (gc.getCollectionCount() > 0) gcCount += gc.getCollectionCount();
            if (gc.getCollectionTime() > 0) gcTimeMs += gc.getCollectionTime();
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("status", "UP");
        out.put("processId", ManagementFactory.getRuntimeMXBean().getName());
        out.put("uptimeSeconds", Math.max(0L, (System.currentTimeMillis() - startupTimeMs) / 1000L));
        out.put("javaVersion", System.getProperty("java.version"));
        out.put("jvmName", System.getProperty("java.vm.name"));
        out.put("osArch", System.getProperty("os.arch"));
        out.put("heapUsedMb", heap.getUsed() / (1024L * 1024L));
        out.put("heapCommittedMb", heap.getCommitted() / (1024L * 1024L));
        out.put("heapMaxMb", heap.getMax() > 0 ? heap.getMax() / (1024L * 1024L) : -1L);
        out.put("gcCount", gcCount);
        out.put("gcTimeMs", gcTimeMs);
        out.put("activeThreadCount", Thread.activeCount());
        out.put("databaseStatus", checkDatabaseStatus());
        out.put("connectionPool", getHikariPoolStats());
        out.put("analysisCacheSize", MarketService.getAnalysisCacheSize());
        out.put("ogdSyncInProgress", dataGovMarketSyncService != null && dataGovMarketSyncService.isSyncInProgress());
        return out;
    }

    public Map<String, Object> getHikariPoolStats() {
        Map<String, Object> pool = new LinkedHashMap<>();
        if (dataSource == null) {
            pool.put("configured", false);
            return pool;
        }
        try {
            HikariDataSource hds = dataSource.unwrap(HikariDataSource.class);
            HikariPoolMXBean mx = hds.getHikariPoolMXBean();
            pool.put("configured", true);
            pool.put("poolName", hds.getPoolName());
            pool.put("maximumPoolSize", hds.getMaximumPoolSize());
            pool.put("minimumIdle", hds.getMinimumIdle());
            pool.put("connectionTimeoutMs", hds.getConnectionTimeout());
            pool.put("leakDetectionThresholdMs", hds.getLeakDetectionThreshold());
            if (mx != null) {
                pool.put("activeConnections", mx.getActiveConnections());
                pool.put("idleConnections", mx.getIdleConnections());
                pool.put("totalConnections", mx.getTotalConnections());
                pool.put("pendingConnections", mx.getThreadsAwaitingConnection());
            } else {
                pool.put("activeConnections", 0);
                pool.put("idleConnections", 0);
                pool.put("totalConnections", 0);
                pool.put("pendingConnections", 0);
            }
        } catch (Exception e) {
            pool.put("configured", false);
            pool.put("error", e.getMessage());
        }
        return pool;
    }

    public String checkDatabaseStatus() {
        if (dataSource == null) return "UNCONFIGURED";
        try (Connection c = dataSource.getConnection()) {
            return c.isValid(2) ? "UP" : "INVALID";
        } catch (Exception e) {
            return "ERROR: " + e.getMessage();
        }
    }

    private String formatPoolSummary() {
        Map<String, Object> stats = getHikariPoolStats();
        if (!Boolean.TRUE.equals(stats.get("configured"))) return "pool=unconfigured";
        return String.format("pool[active=%s, idle=%s, total=%s, pending=%s, max=%s]",
                stats.get("activeConnections"),
                stats.get("idleConnections"),
                stats.get("totalConnections"),
                stats.get("pendingConnections"),
                stats.get("maximumPoolSize"));
    }

    private String formatHeapSummary() {
        MemoryUsage heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
        long usedMb = heap.getUsed() / (1024L * 1024L);
        long committedMb = heap.getCommitted() / (1024L * 1024L);
        long maxMb = heap.getMax() > 0 ? heap.getMax() / (1024L * 1024L) : -1L;
        return String.format("heapUsed=%dMB, heapCommitted=%dMB, heapMax=%dMB", usedMb, committedMb, maxMb);
    }
}
