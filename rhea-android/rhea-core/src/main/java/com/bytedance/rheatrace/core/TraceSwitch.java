/*
 * Copyright (C) 2021 ByteDance Inc
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.bytedance.rheatrace.core;

import android.content.Context;
import android.os.Trace;
import android.util.Log;
import android.widget.Toast;

import androidx.annotation.MainThread;

import com.bytedance.rheatrace.atrace.RheaATrace;
import com.bytedance.rheatrace.common.ReflectUtil;

import java.io.File;
import java.lang.reflect.Method;

class TraceSwitch {

    private static final String TAG = "Rhea:TraceSwitch";

    private static boolean started;


    @MainThread
    static void init(Context context) {
        String processName = ProcessUtil.getProcessName(context);
        boolean isMainProcess = context.getPackageName().equals(processName);
//        if (!isMainProcess) {
//            return;
//        }
        if(!isMainProcess && !RheaATrace.getSecondProcessName().equals(processName)){
            return;
        }
        RheaTrace.isMainProcess = true;
        RheaTrace.mainThreadOnly = RheaATrace.isMainThreadOnly();
        enableAppTracing();
        if (RheaATrace.isStartWhenAppLaunch()) {
            Log.d(TAG, "start tracing when launch app.");
            start(context);
        }else {
            IntentFilter intentFilter = new IntentFilter();

            intentFilter.addAction(TraceReceiver.ACTION_RHEA_TRACE_SWITCH_START);
            intentFilter.addAction(TraceReceiver.ACTION_RHEA_TRACE_SWITCH_STOP);
            Log.d(TAG, "start tracing when launch app.processName "+processName);
            //创建接收者
            TraceReceiver traceReceiver = new TraceReceiver();

            //动态注册广播
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.registerReceiver(traceReceiver, intentFilter);
            }

        }
    }

    @MainThread
    static void start(Context context) {
        if (started) {
            Log.d(TAG, "RheaTrace has been started, just ignore!");
        } else {
            File rheaTraceDir = getRheaTraceDir(context);
            String processName = ProcessUtil.getProcessName(context);
            boolean isMainProcess = context.getPackageName().equals(processName);
            if (isMainProcess){
                HttpServer.start(context, rheaTraceDir);
            }
            boolean result = RheaATrace.start(context, rheaTraceDir,processName);
            Log.d(TAG, "RheaTrace has been started, just ignore! processName "+processName+" result "+result+" isMainProcess "+isMainProcess);
            if (result) {
                started = true;
            } else {
                Toast.makeText(context, "unfortunately, start trace failed! "+isMainProcess, Toast.LENGTH_LONG).show();
            }
        }
    }

    @MainThread
    static void stop(Context context) {
        if (started) {
            boolean result = RheaATrace.stop();
            if (result) {
                started = false;
            } else {
                Toast.makeText(context, "unfortunately, stop trace failed!", Toast.LENGTH_LONG).show();
            }
        } else {
            Log.d(TAG, "RheaTrace has not been started, just ignore!");
        }
    }

    static boolean isStarted() {
        return started;
    }

    static File getRheaTraceDir(Context context) {
        return new File(context.getExternalFilesDir(""), "rhea-trace");
    }

    private static void enableAppTracing() {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.JELLY_BEAN_MR2) {
            return;
        }
        try {
            Method setAppTracingAllowed_method = ReflectUtil.INSTANCE.getDeclaredMethodRecursive(Trace.class, "setAppTracingAllowed", boolean.class);
            setAppTracingAllowed_method.invoke(null, true);
        } catch (Throwable e) {
            e.printStackTrace();
        }
    }

}
