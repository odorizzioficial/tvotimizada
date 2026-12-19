package com.odorizzioficial.tvotimizada.helper;

import android.os.SystemClock;
import android.view.InputDevice;
import android.view.InputEvent;
import android.view.KeyCharacterMap;
import android.view.KeyEvent;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Looper;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

/**
 * Roda NA TV (pelo ADB, com app_process), nao no celular.
 *
 * O "input keyevent" do Android abre uma maquina Java nova a cada tecla, e e
 * isso que deixava o controle lento. Este programa fica aberto enquanto o
 * controle esta em uso: le um codigo de tecla por linha e aperta a tecla na
 * hora. Nao instala nada e some quando a conexao fecha.
 */
public final class KeyServer {

    private KeyServer() {
    }

    public static void main(String[] args) throws Exception {
        // "labels": so manda os nomes dos apps e sai (lista de atalhos do controle).
        if (args.length > 0 && "labels".equals(args[0])) {
            sendLabels();
            return;
        }
        Object manager;
        Method inject;
        try {
            // Android 14 e mais novos.
            Class<?> global = Class.forName("android.hardware.input.InputManagerGlobal");
            manager = global.getMethod("getInstance").invoke(null);
            inject = global.getMethod("injectInputEvent", InputEvent.class, int.class);
        } catch (Throwable newApiMissing) {
            Class<?> im = Class.forName("android.hardware.input.InputManager");
            manager = im.getMethod("getInstance").invoke(null);
            inject = im.getMethod("injectInputEvent", InputEvent.class, int.class);
        }

        System.out.println("READY");
        System.out.flush();

        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String line;
        while ((line = in.readLine()) != null) {
            line = line.trim();
            if (line.isEmpty()) continue;
            if (line.equals("q")) break;
            int code;
            try {
                code = Integer.parseInt(line);
            } catch (NumberFormatException e) {
                continue;
            }
            try {
                press(manager, inject, code);
            } catch (Throwable ignored) {
                // Uma tecla que falhou nao derruba o controle.
            }
        }
    }

    /**
     * Manda o nome de cada app como aparece na TV ("Netflix", "YouTube"...),
     * uma linha "LBL pacote<TAB>nome" por app e "LBLEND" no fim.
     */
    private static void sendLabels() {
        PrintStream out = System.out;
        try {
            PackageManager pm = systemContext().getPackageManager();
            List<ApplicationInfo> apps = pm.getInstalledApplications(0);
            for (ApplicationInfo ai : apps) {
                try {
                    CharSequence label = pm.getApplicationLabel(ai);
                    if (label == null) continue;
                    String clean = label.toString().replace('\t', ' ').replace('\n', ' ').trim();
                    if (!clean.isEmpty()) out.println("LBL " + ai.packageName + "\t" + clean);
                } catch (Throwable ignored) {
                    // Um app com problema nao atrapalha os outros.
                }
            }
        } catch (Throwable ignored) {
            // Sem nomes: o app usa os nomes que ja conhece.
        }
        out.println("LBLEND");
        out.flush();
    }

    private static Context context;

    /** Contexto do sistema dentro do app_process (o mesmo truque que o scrcpy usa). */
    private static Context systemContext() throws Exception {
        if (context != null) return context;
        if (Looper.getMainLooper() == null) Looper.prepareMainLooper();
        Class<?> at = Class.forName("android.app.ActivityThread");
        Constructor<?> ctor = at.getDeclaredConstructor();
        ctor.setAccessible(true);
        Object thread = ctor.newInstance();
        Field current = at.getDeclaredField("sCurrentActivityThread");
        current.setAccessible(true);
        current.set(null, thread);
        Method get = at.getDeclaredMethod("getSystemContext");
        context = (Context) get.invoke(thread);
        return context;
    }

    private static void press(Object manager, Method inject, int code) throws Exception {
        long now = SystemClock.uptimeMillis();
        KeyEvent down = new KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0, 0,
                KeyCharacterMap.VIRTUAL_KEYBOARD, 0, 0, InputDevice.SOURCE_KEYBOARD);
        KeyEvent up = new KeyEvent(now, SystemClock.uptimeMillis(), KeyEvent.ACTION_UP, code, 0, 0,
                KeyCharacterMap.VIRTUAL_KEYBOARD, 0, 0, InputDevice.SOURCE_KEYBOARD);
        // 0 = INJECT_INPUT_EVENT_MODE_ASYNC: nao espera a tela reagir.
        inject.invoke(manager, down, 0);
        inject.invoke(manager, up, 0);
    }
}
