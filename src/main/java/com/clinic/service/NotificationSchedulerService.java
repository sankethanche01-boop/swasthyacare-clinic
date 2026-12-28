package com.clinic.service;

import com.clinic.dao.NotificationDao;
import com.clinic.dto.NotificationAlert;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Multithreaded background notification service powered by ScheduledExecutorService.
 * Periodically scans upcoming appointments, marks consultation-date reminders due today
 * as SENT, logs reminder dispatches, and serves live alerts to /api/notifications.
 */
@Service
public class NotificationSchedulerService implements DisposableBean {

    private static final Logger log = LoggerFactory.getLogger(NotificationSchedulerService.class);

    private final NotificationDao notificationDao;
    private final long pollIntervalSeconds;
    private final int lookaheadDays;
    private final ScheduledExecutorService executor;
    private final AtomicReference<List<NotificationAlert>> cachedAlerts =
            new AtomicReference<>(Collections.emptyList());

    public NotificationSchedulerService(
            NotificationDao notificationDao,
            @Value("${clinic.notifications.poll-interval-seconds:60}") long pollIntervalSeconds,
            @Value("${clinic.notifications.lookahead-days:7}") int lookaheadDays
    ) {
        this.notificationDao = notificationDao;
        this.pollIntervalSeconds = Math.max(15, pollIntervalSeconds);
        this.lookaheadDays = Math.max(1, lookaheadDays);
        this.executor = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "clinic-notification-scheduler");
            thread.setDaemon(true);
            return thread;
        });
    }

    @EventListener(ApplicationReadyEvent.class)
    public void startScheduler() {
        log.info("Starting consultation notification scheduler (interval={}s, lookahead={}d)",
                pollIntervalSeconds, lookaheadDays);
        executor.scheduleWithFixedDelay(this::scanAndRefresh, 3, pollIntervalSeconds, TimeUnit.SECONDS);
    }

    public void scanAndRefresh() {
        try {
            int dispatched = notificationDao.markDueRemindersAsSent(LocalDate.now());
            List<NotificationAlert> upcoming = notificationDao.findUpcomingAlerts(lookaheadDays, null);
            cachedAlerts.set(Collections.unmodifiableList(upcoming));

            if (dispatched > 0) {
                log.info("Dispatched {} consultation-date reminder(s) for today.", dispatched);
            }
            upcoming.stream()
                    .filter(NotificationAlert::isDueToday)
                    .filter(alert -> !"READ".equalsIgnoreCase(alert.getStatus()))
                    .limit(5)
                    .forEach(alert -> log.info("[REMINDER -> {}] {}", alert.getPatientEmail(), alert.getMessage()));
        } catch (Exception ex) {
            log.warn("Notification scan skipped (database may not be reachable yet): {}", ex.getMessage());
        }
    }

    public List<NotificationAlert> getAlertsForDoctor(Integer doctorId) {
        return notificationDao.findUpcomingAlertsForDoctor(lookaheadDays, doctorId);
    }

    public List<NotificationAlert> getAlerts(String emailFilter) {
        if (emailFilter != null && !emailFilter.isBlank()) {
            return notificationDao.findUpcomingAlerts(lookaheadDays, emailFilter.trim());
        }
        List<NotificationAlert> current = cachedAlerts.get();
        if (current.isEmpty()) {
            try {
                List<NotificationAlert> fresh = notificationDao.findUpcomingAlerts(lookaheadDays, null);
                cachedAlerts.set(Collections.unmodifiableList(fresh));
                return fresh;
            } catch (Exception ex) {
                log.debug("Fallback alert query failed: {}", ex.getMessage());
            }
        }
        return current;
    }

    public void markAsRead(Integer notificationId) {
        notificationDao.markAsRead(notificationId);
        scanAndRefresh();
    }

    @Override
    public void destroy() {
        log.info("Shutting down consultation notification scheduler...");
        executor.shutdown();
        try {
            if (!executor.awaitTermination(5, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException ex) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
