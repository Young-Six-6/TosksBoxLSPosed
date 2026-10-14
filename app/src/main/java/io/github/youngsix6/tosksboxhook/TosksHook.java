package io.github.youngsix6.tosksboxhook;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public final class TosksHook implements IXposedHookLoadPackage {
    private static final String PKG = "com.tosks.box";

    @Override public void handleLoadPackage(final XC_LoadPackage.LoadPackageParam lpparam) throws Throwable {
        if (!PKG.equals(lpparam.packageName)) return;
        final ClassLoader cl = lpparam.classLoader;
        final Class<?> xkx = XposedHelpers.findClass("com.tosks.box.xkxjsn", cl);
        final Class<?> rn591 = XposedHelpers.findClass("com.tosks.box.rn_591", cl);

        // Keep the startup method untouched.  It is a void initializer and its
        // internal state is consumed immediately by rn_12060; swallowing an
        // exception here leaves the initializer half-built and produces a later
        // null Context crash.
        log("loaded startup probe (startup method untouched)");
        padStartupTable(xkx);
        hookStartupKey(cl);
        hookPoisonState(cl);
        try {
            XposedHelpers.setStaticIntField(rn591, "rn_619", 1);
            log("rn_619 := 1");
        } catch (Throwable t) { log(t); }
        keepGateOpen(cl, rn591);
        hookDecision(xkx);
        hookMembershipView(cl, rn591);
        hookFeatureDispatch(cl, xkx);
        hookActivityResume(xkx);
    }

    /**
     * rn_619 is read through the obfuscated DialogX helper and is also reset
     * during the application's normal startup.  Setting it once from
     * handleLoadPackage is therefore too early.  Keep both the field and the
     * accessor at the licensed value for the lifetime of this process.
     */
    private static void keepGateOpen(final ClassLoader cl, final Class<?> rn591) {
        try {
            Class<?> gate = XposedHelpers.findClass(
                    "com.kongzue.dialogx.util.۟ۦۧۥ۟", cl);
            XposedBridge.hookAllMethods(gate, "۟ۧ۠۠ۧ", new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam p) {
                    try { XposedHelpers.setStaticIntField(rn591, "rn_619", 1); }
                    catch (Throwable ignored) { }
                }
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    // DO NOT overwrite this result.
                    //
                    // The deobfuscated call site is:
                    //
                    //   ۢۥۢۤ()I
                    //       invoke-static {}, ...۟ۦۧۥ۟;->۟ۧ۠۠ۧ()I
                    //       move-result v0
                    //       if-gez v0, :cond_0          ; negative == "read the real field"
                    //       sget v0, Lcom/tosks/box/rn_591;->rn_619:I
                    //       return v0
                    //       :cond_0
                    //       const v0, 0x0
                    //       return v0
                    //
                    // The accessor naturally returns a NEGATIVE sentinel (-244) that means
                    // "go read rn_619".  Forcing it to a positive value (1) makes if-gez
                    // fail, so the call site returns the literal 0 and EVERY feature gate
                    // short-circuits straight to "此功能需要会员".
                    //
                    // Observed in the LSPosed log before this fix:
                    //     TosksHook: gate accessor -> -244 (forced 1)
                    // and no "decision" line was ever logged, i.e. the shared decision was
                    // never reached.  Leave the sentinel intact; rn_619 is kept at 1 above.
                    if (p.getResult() instanceof Integer && ((Integer) p.getResult()) >= 0) {
                        log("gate accessor -> " + p.getResult() + " (unexpected, left as-is)");
                    }
                }
            });
            log("gate accessor hooked (sentinel preserved)");
        } catch (Throwable t) { log("gate accessor hook failed: " + t); }

        final Handler h = new Handler(Looper.getMainLooper());
        h.post(new Runnable() {
            @Override public void run() {
                try { XposedHelpers.setStaticIntField(rn591, "rn_619", 1); }
                catch (Throwable ignored) { }
                h.postDelayed(this, 250);
            }
        });
        log("rn_619 keep-alive installed");
    }

    private static void hookStartupKey(ClassLoader cl) {
        try {
            Class<?> c = XposedHelpers.findClass("com.googlecode.d2j.dex.writer.ev.ۣ۠", cl);
            XposedHelpers.findAndHookMethod(c, "۠۟ۡۡ", Object.class, new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    Object a = p.args.length == 0 ? null : p.args[0];
                    if ("۠ۧۡ".equals(String.valueOf(a))) {
                        log("startup key " + a + " -> " + p.getResult());
                    }
                }
            });
            log("startup key probe installed");
        } catch (Throwable t) { log(t); }
    }

    private static void hookPoisonState(ClassLoader cl) {
        try {
            Class<?> c = XposedHelpers.findClass("com.googlecode.d2j.reader.zip.۟ۢۢۧۢ", cl);
            XposedHelpers.findAndHookMethod(c, "ۦ۠ۡۢ", Object.class, new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    Object a = p.args.length == 0 ? null : p.args[0];
                    Object r = p.getResult();
                    if ("ۣۣۧ".equals(String.valueOf(a)) || (r instanceof Integer && ((Integer) r) == 1754503)) {
                        if (r instanceof Integer && ((Integer) r) == 1754503) {
                            // 1754503 is the protection branch. 1755620
                            // enters the normal context-initialisation edge,
                            // then returns to the state machine.
                            p.setResult(1755620);
                            r = 1755620;
                        }
                        log("poison-state " + a + " -> " + r);
                    }
                }
            });
            log("poison-state probe installed");
        } catch (Throwable t) { log(t); }
    }

    private static void hookStartupException(Class<?> xkx) {
        try {
            XposedHelpers.findAndHookMethod(xkx, "rn_12059", new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    Throwable t = p.getThrowable();
                    if (t != null) {
                        log("rn_12059 swallowed: " + t);
                        p.setThrowable(null);
                        p.setResult(null);
                    }
                }
            });
            log("startup exception hook installed");
        } catch (Throwable t) { log(t); }
    }

    private static void hookStackWrapper(ClassLoader cl) {
        try {
            Class<?> c = XposedHelpers.findClass("com.liubs.jareditor.decompile.ۤۢۡۦ", cl);
            XposedHelpers.findAndHookMethod(c, "۟ۦۢ۠۠", Object.class, new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    Object r = p.getResult();
                    if (!(r instanceof StackTraceElement[])) return;
                    StackTraceElement[] src = (StackTraceElement[]) r;
                    ArrayList<StackTraceElement> out = new ArrayList<>();
                    for (StackTraceElement e : src) {
                        String n = e.getClassName().toLowerCase();
                        if (!n.contains("xposed") && !n.contains("lsposed") && !n.contains("edxp")) out.add(e);
                    }
                    if (out.isEmpty() && src.length > 0) out.add(src[0]);
                    p.setResult(out.toArray(new StackTraceElement[0]));
                }
            });
            log("stack wrapper hooked");
        } catch (Throwable t) { log(t); }
    }

    private static void padStartupTable(Class<?> xkx) {
        try {
            XposedHelpers.findAndHookMethod(xkx, "ۣ۟ۧۤ۟", new XC_MethodHook() {
                private int calls;
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    Object r = p.getResult();
                    if (!(r instanceof short[])) return;
                    short[] src = (short[]) r;
                    if (src.length > 4096) return;
                    short[] dst = Arrays.copyOf(src, 4096);
                    p.setResult(dst);
                    // The app calls this getter constantly (the log filled up with
                    // 16k+ identical lines).  Log only the first few so the real
                    // diagnostics stay readable.
                    if (calls++ < 3) log("padded startup table " + src.length + " -> " + dst.length);
                }
            });
        } catch (Throwable t) { log(t); }
    }

    private static void hookDecision(Class<?> xkx) {
        try {
            XC_MethodHook gate = new XC_MethodHook() {
                private int calls;
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    Object real = p.getResult();
                    if (calls++ < 40) {
                        log("decision " + p.method.getName() + " real=" + real
                                + " argc=" + p.args.length);
                    }
                    // This is the common membership gate used by the feature
                    // cards.  Keep the original call for side effects, then
                    // make the gate pass for the caller.
                    p.setResult(Boolean.TRUE);
                }
            };
            // The reference script addresses this symbol by an overload with
            // Object.  hookAllMethods also catches the same obfuscated symbol
            // when the optimizer emits a bridge or a different erased type.
            java.util.Set<XC_MethodHook.Unhook> hooks =
                    XposedBridge.hookAllMethods(xkx, "ۣۥۧۤ", gate);
            log("decision hooks installed=" + hooks.size());
        } catch (Throwable t) { log(t); }
    }

    private static void hookFeatureDispatch(ClassLoader cl, final Class<?> xkx) {
        try {
            XposedHelpers.findAndHookMethod(xkx, "rn_6156", int.class, new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam p) {
                    Object gate = null;
                    try { gate = XposedHelpers.getStaticIntField(xkx, "rn_619"); } catch (Throwable ignored) { }
                    Object r = null;
                    try {
                        Class<?> c = XposedHelpers.findClass("com.tosks.box.rn_591", cl);
                        r = XposedHelpers.getStaticIntField(c, "rn_619");
                    } catch (Throwable ignored) { }
                    log("rn_6156(featureId=" + p.args[0] + ") rn_619=" + r);
                    showIndicator(cl, xkx);
                }
            });
            log("feature dispatch hook installed");
        } catch (Throwable t) { log("feature dispatch hook failed: " + t); }
    }

    private static void hookMembershipView(ClassLoader cl, final Class<?> rn591) {
        try {
            // rn_10537 is declared on rn_10481, the superclass of the
            // rn_10693 ImageView wrapper.  Hook both getter and setter forms;
            // the getter is the value consumed by xkxjsn.ۣۥۧۤ(Object).
            Class<?> c = XposedHelpers.findClass(
                    "rn_443.rn_444.rn_445.rn_10481", cl);
            XC_MethodHook membership = new XC_MethodHook() {
                private int calls;
                private Object memberWrapper;
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    Object real = p.getResult();
                    if (p.method instanceof Method && ((Method) p.method).getReturnType() == boolean.class) {
                        if (calls++ < 40) log("membership " + p.method + " real=" + real + " -> true");
                        p.setResult(Boolean.TRUE);
                    }
                }
                @Override protected void beforeHookedMethod(MethodHookParam p) {
                    // rn_602 is the membership indicator.  The app may hide
                    // it while refreshing the home page; do not let that
                    // reset the real membership state.
                    try {
                        Object inst = XposedHelpers.callStaticMethod(
                                XposedHelpers.findClass("com.google.android.material.stateful.ۦۨۨ", cl),
                                "ۨ۟۠ۤ");
                        Object w = XposedHelpers.getObjectField(inst, "rn_602");
                        if (w == p.thisObject && p.args.length == 1 && p.args[0] instanceof Boolean
                                && !((Boolean) p.args[0])) {
                            p.args[0] = Boolean.TRUE;
                            log("rn_602 hide blocked");
                        }
                    } catch (Throwable ignored) { }
                }
            };
            java.util.Set<XC_MethodHook.Unhook> hooks =
                    XposedBridge.hookAllMethods(c, "rn_10537", membership);
            log("membership hooks installed=" + hooks.size());
        } catch (Throwable t) { log("membership view hook failed: " + t); }
    }

    private static void hookActivityResume(final Class<?> xkx) {
        XposedHelpers.findAndHookMethod(Activity.class, "onResume", new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam p) {
                if (!xkx.isInstance(p.thisObject)) return;
                final Activity a = (Activity) p.thisObject;
                new Handler(Looper.getMainLooper()).postDelayed(() -> showIndicator(null, xkx), 150);
            }
        });
    }

    private static void showIndicator(ClassLoader cl, Class<?> xkx) {
        try {
            Object inst = null;
            // rn_602 belongs to the real rn_591 singleton.  The singleton is
            // returned by the obfuscated material-stateful getter, not by a
            // static field on xkxjsn.
            if (cl != null) {
                Class<?> s = XposedHelpers.findClass("com.google.android.material.stateful.ۦۨۨ", cl);
                Object getter = XposedHelpers.callStaticMethod(s, "ۨ۟۠ۤ");
                inst = getter;
            }
            if (inst == null) {
                try { inst = XposedHelpers.getStaticObjectField(xkx, "rn_6071"); }
                catch (Throwable ignored) { }
            }
            if (inst == null) return;
            Object wrapper = XposedHelpers.getObjectField(inst, "rn_602");
            if (wrapper == null) return;
            Method getView = wrapper.getClass().getMethod("getView");
            Object raw = getView.invoke(wrapper);
            if (raw instanceof View) {
                View v = (View) raw;
                int old = v.getVisibility();
                v.setVisibility(View.VISIBLE);
                if (old != View.VISIBLE) log("rn_602 visibility " + old + " -> 0");
            }
        } catch (Throwable t) { log(t); }
    }

    private static void log(Throwable t) { XposedBridge.log("TosksHook: " + t); }
    private static void log(String s) { XposedBridge.log("TosksHook: " + s); }
}
