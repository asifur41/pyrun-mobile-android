# Called reflectively from Python (Chaquopy). Must not be renamed or stripped.
-keep class com.pyrun.mobile.runtime.OutputSink { public *; }
-keep class com.pyrun.mobile.runtime.InputChannel { public *; }
