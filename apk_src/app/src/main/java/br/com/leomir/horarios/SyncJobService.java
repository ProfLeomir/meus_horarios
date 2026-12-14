package br.com.leomir.horarios;

import android.app.job.JobParameters;
import android.app.job.JobService;

public class SyncJobService extends JobService {
    @Override
    public boolean onStartJob(JobParameters params) {
        new Thread(() -> {
            try {
                boolean ok = ScheduleRepository.syncFromWeb(getApplicationContext());
                if (ok) {
                    AlarmScheduler.scheduleAll(getApplicationContext());
                }
                WidgetUpdater.updateAllWidgets(getApplicationContext());
            } finally {
                jobFinished(params, false);
            }
        }).start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return true;
    }
}
