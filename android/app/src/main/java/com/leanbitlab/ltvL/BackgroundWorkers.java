package com.omeda.arc;

import android.os.Process;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/** Only discretionary workers use Android's background scheduling priority.
 * The UI and Media3 playback threads keep their existing priorities. */
final class BackgroundWorkers {
    static ThreadFactory factory(String label){
        AtomicInteger next=new AtomicInteger();
        return job->new Thread(()->{
            try{Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);}
            catch(RuntimeException ignored){}
            job.run();
        },"PL-"+label+"-"+next.incrementAndGet());
    }
}
