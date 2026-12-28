package ru.personalpro24.antizvonok;

import java.util.Calendar;

final class CallStats {
    private CallStats(){}
    static long[] dayStarts(Calendar now,int days){
        Calendar day=(Calendar)now.clone();
        day.set(Calendar.HOUR_OF_DAY,0);day.set(Calendar.MINUTE,0);
        day.set(Calendar.SECOND,0);day.set(Calendar.MILLISECOND,0);
        day.add(Calendar.DAY_OF_YEAR,1-days);
        long[] result=new long[days+1];
        for(int i=0;i<result.length;i++){result[i]=day.getTimeInMillis();day.add(Calendar.DAY_OF_YEAR,1);}
        return result;
    }
    static int[] counts(long[] times,long[] starts,long now){
        int[] counts=new int[starts.length-1];
        for(long time:times){
            if(time>now||time<starts[0])continue;
            for(int i=counts.length-1;i>=0;i--)if(time>=starts[i]&&time<starts[i+1]){counts[i]++;break;}
        }
        return counts;
    }
}
