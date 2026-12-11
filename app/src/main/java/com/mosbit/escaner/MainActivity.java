package com.mosbit.escaner;

import android.app.Activity;
import android.app.KeyguardManager;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.InstallSourceInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class MainActivity extends Activity {

    private static final int ROJO = Color.rgb(229, 57, 53);
    private static final int AMARILLO = Color.rgb(251, 192, 45);
    private static final int VERDE = Color.rgb(67, 160, 71);
    private static final int FONDO = Color.rgb(18, 18, 24);
    private static final int TEXTO = Color.rgb(235, 235, 240);

    // Palabras que suelen aparecer en apps espía / de monitoreo
    private static final String[] PALABRAS_ESPIA = {
            "spy", "espia", "monitor", "tracker", "track", "stealth", "hidden", "oculto",
            "keylog", "spyware", "parental", "flexispy", "mspy", "hoverwatch", "cocospy",
            "spyic", "mspy.lite", "systemupdate", "eyezy", "xnspy", "thetruthspy", "spyzie", "clevguard", "kidsguard",
            "highster", "spymaster", "phonesheriff", "mobistealth", "cerberus", "talklog",
            "catwatchful", "spyhuman", "androidmonitor", "fonemonitor"
    };

    // Nombres que imitan al sistema para esconderse
    private static final String[] NOMBRES_FALSOS = {
            "system service", "system update", "sync service", "servicio del sistema",
            "wifi service", "update service", "device health", "android services",
            "system framework", "google services", "play services update"
    };

    private static final String[][] PERMISOS_SENSIBLES = {
            {"android.permission.READ_SMS", "leer SMS"},
            {"android.permission.RECEIVE_SMS", "recibir SMS"},
            {"android.permission.READ_CALL_LOG", "registro de llamadas"},
            {"android.permission.RECORD_AUDIO", "micrófono"},
            {"android.permission.CAMERA", "cámara"},
            {"android.permission.ACCESS_FINE_LOCATION", "ubicación exacta"},
            {"android.permission.ACCESS_BACKGROUND_LOCATION", "ubicación en segundo plano"},
            {"android.permission.READ_CONTACTS", "contactos"},
            {"android.permission.PROCESS_OUTGOING_CALLS", "llamadas salientes"},
    };

    private LinearLayout lista;
    private int rojos, amarillos;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(FONDO);
        lista = new LinearLayout(this);
        lista.setOrientation(LinearLayout.VERTICAL);
        int p = dp(16);
        lista.setPadding(p, p * 2, p, p * 2);
        sv.addView(lista);
        setContentView(sv);
        pantallaInicio();
    }

    private void pantallaInicio() {
        lista.removeAllViews();
        titulo("Mosbit Escáner", 26);
        texto("Revisa este celular en busca de señales de espionaje: apps espía, apps ocultas, "
                + "accesos peligrosos, depuración USB, certificados y VPN sospechosas.", TEXTO, 15);
        Button btn = new Button(this);
        btn.setText("ESCANEAR AHORA");
        btn.setTextSize(18);
        btn.setOnClickListener(v -> escanear());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(64));
        lp.topMargin = dp(24);
        lista.addView(btn, lp);
    }

    private void escanear() {
        lista.removeAllViews();
        rojos = 0;
        amarillos = 0;
        titulo("Resultado del escaneo", 24);
        LinearLayout resumen = new LinearLayout(this);
        resumen.setOrientation(LinearLayout.VERTICAL);
        lista.addView(resumen);

        PackageManager pm = getPackageManager();
        List<PackageInfo> paquetes;
        try {
            paquetes = pm.getInstalledPackages(PackageManager.GET_PERMISSIONS);
        } catch (Exception e) {
            paquetes = new ArrayList<>();
        }

        revisarAccesibilidad(pm);
        revisarAdministradores(pm);
        revisarNotificaciones(pm);
        revisarApps(pm, paquetes);
        revisarSistema();

        // Resumen arriba
        String veredicto;
        int color;
        if (rojos > 0) {
            veredicto = "⚠ ALERTA: " + rojos + " señal(es) graves encontradas. Revisa las marcadas en rojo.";
            color = ROJO;
        } else if (amarillos > 0) {
            veredicto = "Atención: " + amarillos + " cosa(s) para revisar, nada grave confirmado.";
            color = AMARILLO;
        } else {
            veredicto = "✔ No se encontraron señales de espionaje.";
            color = VERDE;
        }
        TextView tv = crearTexto(veredicto, color, 18);
        tv.setTypeface(null, Typeface.BOLD);
        resumen.addView(tv);
        resumen.addView(crearTexto("Toca cualquier app marcada para abrir su información y desinstalarla.", TEXTO, 13));

        seccion("Qué hacer si algo sale en rojo");
        texto("1. Cambia desde OTRO dispositivo la contraseña de tu cuenta Google, WhatsApp (activa verificación en dos pasos) y redes.\n"
                + "OJO: si sospechas de alguien cercano, al borrar la app espía esa persona puede notar que ya no recibe datos.\n"
                + "2. Desinstala la app sospechosa (si no deja, primero quítale 'Administrador del dispositivo').\n"
                + "3. Revisa en WhatsApp > Dispositivos vinculados y cierra los que no reconozcas.\n"
                + "4. Pon bloqueo de pantalla con PIN que el amigo no sepa.\n"
                + "5. Si sigue raro: copia de seguridad de fotos y restablecer de fábrica.", TEXTO, 14);

        Button otra = new Button(this);
        otra.setText("VOLVER A ESCANEAR");
        otra.setOnClickListener(v -> escanear());
        lista.addView(otra);
    }

    // ---------- Revisiones ----------

    private void revisarAccesibilidad(PackageManager pm) {
        seccion("Servicios de accesibilidad activos");
        texto("Las apps espía casi siempre usan esto para leer la pantalla y lo que escribes.", Color.GRAY, 12);
        List<String> pkgs = paquetesDeSetting(Settings.Secure.getString(getContentResolver(), "enabled_accessibility_services"));
        if (pkgs.isEmpty()) { ok("Ninguno activo"); return; }
        for (String pkg : pkgs) {
            boolean sistema = esSistema(pm, pkg);
            if (sistema) item(pkg, nombre(pm, pkg) + " (del sistema)", AMARILLO, false);
            else item(pkg, nombre(pm, pkg) + " — puede leer todo lo que ves y escribes", ROJO, true);
        }
    }

    private void revisarAdministradores(PackageManager pm) {
        seccion("Administradores del dispositivo");
        texto("Una app espía se pone de administrador para que no la puedas desinstalar.", Color.GRAY, 12);
        DevicePolicyManager dpm = (DevicePolicyManager) getSystemService(Context.DEVICE_POLICY_SERVICE);
        List<ComponentName> admins = dpm == null ? null : dpm.getActiveAdmins();
        if (admins == null || admins.isEmpty()) { ok("Ninguno"); return; }
        for (ComponentName c : admins) {
            String pkg = c.getPackageName();
            if (esConocidoSeguro(pkg)) item(pkg, nombre(pm, pkg) + " (normal: buscar mi dispositivo)", VERDE, false);
            else if (esSistema(pm, pkg)) item(pkg, nombre(pm, pkg) + " (del sistema)", AMARILLO, false);
            else item(pkg, nombre(pm, pkg) + " — es administrador, revisa si tú lo pusiste", ROJO, true);
        }
        Button b = new Button(this);
        b.setText("Abrir ajustes de administradores");
        b.setOnClickListener(v -> abrir(new Intent().setComponent(new ComponentName("com.android.settings",
                "com.android.settings.DeviceAdminSettings")), Settings.ACTION_SECURITY_SETTINGS));
        lista.addView(b);
    }

    private void revisarNotificaciones(PackageManager pm) {
        seccion("Apps que leen tus notificaciones");
        texto("Con esto pueden leer mensajes de WhatsApp, SMS y códigos de verificación.", Color.GRAY, 12);
        List<String> pkgs = paquetesDeSetting(Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners"));
        if (pkgs.isEmpty()) { ok("Ninguna"); return; }
        for (String pkg : pkgs) {
            if (esSistema(pm, pkg) || esConocidoSeguro(pkg)) item(pkg, nombre(pm, pkg), AMARILLO, false);
            else item(pkg, nombre(pm, pkg) + " — lee tus notificaciones", ROJO, true);
        }
    }

    private void revisarApps(PackageManager pm, List<PackageInfo> paquetes) {
        seccion("Apps sospechosas instaladas");
        texto("Se revisaron " + paquetes.size() + " apps (nombres espía, apps sin icono, instaladas por fuera de Play Store con permisos peligrosos).", Color.GRAY, 12);
        int encontrados = 0;
        Set<String> conIcono = new HashSet<>();
        Intent launcher = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        try {
            for (android.content.pm.ResolveInfo ri : pm.queryIntentActivities(launcher, 0))
                conIcono.add(ri.activityInfo.packageName);
        } catch (Exception ignored) { }

        for (PackageInfo pi : paquetes) {
            ApplicationInfo ai = pi.applicationInfo;
            if (ai == null || pi.packageName.equals(getPackageName())) continue;
            boolean sistema = (ai.flags & (ApplicationInfo.FLAG_SYSTEM | ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0;
            if (sistema) continue;

            String pkg = pi.packageName;
            String nom = nombre(pm, pkg);
            String busca = (pkg + " " + nom).toLowerCase(Locale.ROOT);
            String instalador = instalador(pm, pkg);
            boolean dePlay = "com.android.vending".equals(instalador);
            boolean sinIcono = !conIcono.contains(pkg);
            List<String> sensibles = permisosConcedidos(pi);

            List<String> motivos = new ArrayList<>();
            boolean grave = false;
            for (String w : PALABRAS_ESPIA) if (busca.contains(w)) { motivos.add("nombre típico de app espía (" + w + ")"); grave = true; break; }
            for (String w : NOMBRES_FALSOS) if (nom.toLowerCase(Locale.ROOT).contains(w)) { motivos.add("se hace pasar por app del sistema"); grave = true; break; }
            if (busca.contains("muse") && !busca.contains("museum")) { motivos.add("se llama 'Muse' — verifica si tú la instalaste y qué accesos tiene"); }
            if (sinIcono && !sensibles.isEmpty()) {
                motivos.add("no tiene icono (oculta) y tiene acceso a: " + String.join(", ", sensibles));
                grave = true;
            }
            if (!dePlay && sensibles.size() >= 3) {
                motivos.add("instalada fuera de Play Store (" + (instalador == null ? "origen desconocido" : instalador) + ") con acceso a: " + String.join(", ", sensibles));
            }
            if (motivos.isEmpty()) continue;
            encontrados++;
            item(pkg, nom + "\n   • " + String.join("\n   • ", motivos), grave ? ROJO : AMARILLO, grave);
        }
        if (encontrados == 0) ok("No se encontraron apps sospechosas");
    }

    private void revisarSistema() {
        seccion("Configuración del celular");
        // Depuración USB
        int adb = Settings.Global.getInt(getContentResolver(), Settings.Global.ADB_ENABLED, 0);
        if (adb == 1) linea("Depuración USB ACTIVADA — permite instalar cosas desde un PC. Desactívala si no la usas.", AMARILLO, true);
        else linea("Depuración USB desactivada", VERDE, false);

        int dev = Settings.Global.getInt(getContentResolver(), Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0);
        if (dev == 1) linea("Opciones de desarrollador activadas (revisa si tú las activaste)", AMARILLO, true);

        // Bloqueo de pantalla
        KeyguardManager km = (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);
        if (km != null && !km.isDeviceSecure()) linea("SIN bloqueo de pantalla — cualquiera puede tomar el celular e instalar algo.", ROJO, true);
        else linea("Tiene bloqueo de pantalla", VERDE, false);

        // Root
        String[] rutasSu = {"/system/bin/su", "/system/xbin/su", "/sbin/su", "/su/bin/su", "/data/local/xbin/su", "/data/local/bin/su", "/system/app/Superuser.apk"};
        boolean root = false;
        for (String r : rutasSu) if (new File(r).exists()) { root = true; break; }
        if (root) linea("El celular está ROOTEADO — una app espía puede tener control total.", ROJO, true);
        else linea("No está rooteado", VERDE, false);

        // VPN
        if (vpnActiva()) linea("Hay una VPN activa — si no la pusiste tú, alguien puede ver tu tráfico.", AMARILLO, true);
        else linea("Sin VPN activa", VERDE, false);

        // Certificados de usuario
        int certs = certificadosUsuario();
        if (certs > 0) linea(certs + " certificado(s) instalados por usuario — permiten espiar conexiones. Revisa en Ajustes > Seguridad > Credenciales de usuario.", ROJO, true);
        else linea("Sin certificados de usuario instalados", VERDE, false);

        // Parche de seguridad
        if (Build.VERSION.SDK_INT >= 23) linea("Parche de seguridad: " + Build.VERSION.SECURITY_PATCH + " (Android " + Build.VERSION.RELEASE + ")", TEXTO, false);

        Button pp = new Button(this);
        pp.setText("Abrir Google Play Protect y escanear");
        pp.setOnClickListener(v -> abrir(new Intent("com.google.android.gms.security.settings.VerifyAppsSettingsActivity")
                .setPackage("com.google.android.gms"), Settings.ACTION_SECURITY_SETTINGS));
        lista.addView(pp);
    }

    // ---------- Utilidades ----------

    private List<String> paquetesDeSetting(String valor) {
        List<String> out = new ArrayList<>();
        if (valor == null || valor.trim().isEmpty()) return out;
        for (String s : valor.split(":")) {
            ComponentName c = ComponentName.unflattenFromString(s);
            String pkg = c != null ? c.getPackageName() : s.split("/")[0];
            if (!pkg.isEmpty() && !out.contains(pkg)) out.add(pkg);
        }
        return out;
    }

    private boolean esSistema(PackageManager pm, String pkg) {
        try {
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            return (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
        } catch (Exception e) { return false; }
    }

    private boolean esConocidoSeguro(String pkg) {
        return pkg.equals("com.google.android.gms") || pkg.startsWith("com.samsung.")
                || pkg.startsWith("com.sec.") || pkg.equals("com.google.android.apps.adm")
                || pkg.startsWith("com.huawei.") || pkg.startsWith("com.xiaomi.") || pkg.startsWith("com.miui.");
    }

    private String nombre(PackageManager pm, String pkg) {
        try { return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString(); }
        catch (Exception e) { return pkg; }
    }

    private String instalador(PackageManager pm, String pkg) {
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                InstallSourceInfo isi = pm.getInstallSourceInfo(pkg);
                return isi.getInstallingPackageName();
            }
            return pm.getInstallerPackageName(pkg);
        } catch (Exception e) { return null; }
    }

    private List<String> permisosConcedidos(PackageInfo pi) {
        List<String> out = new ArrayList<>();
        if (pi.requestedPermissions == null || pi.requestedPermissionsFlags == null) return out;
        for (int i = 0; i < pi.requestedPermissions.length; i++) {
            if ((pi.requestedPermissionsFlags[i] & PackageInfo.REQUESTED_PERMISSION_GRANTED) == 0) continue;
            for (String[] ps : PERMISOS_SENSIBLES)
                if (ps[0].equals(pi.requestedPermissions[i]) && !out.contains(ps[1])) out.add(ps[1]);
        }
        return out;
    }

    private boolean vpnActiva() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            for (Network n : cm.getAllNetworks()) {
                NetworkCapabilities nc = cm.getNetworkCapabilities(n);
                if (nc != null && nc.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return true;
            }
        } catch (Exception ignored) { }
        return false;
    }

    private int certificadosUsuario() {
        int n = 0;
        try {
            KeyStore ks = KeyStore.getInstance("AndroidCAStore");
            ks.load(null, null);
            for (Enumeration<String> e = ks.aliases(); e.hasMoreElements(); )
                if (e.nextElement().startsWith("user:")) n++;
        } catch (Exception ignored) { }
        return n;
    }

    private void abrir(Intent principal, String respaldo) {
        try { startActivity(principal); }
        catch (Exception e) {
            try { startActivity(new Intent(respaldo)); } catch (Exception ignored) { }
        }
    }

    // ---------- UI ----------

    private void titulo(String t, int size) {
        TextView tv = crearTexto(t, Color.WHITE, size);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setPadding(0, 0, 0, dp(8));
        lista.addView(tv);
    }

    private void seccion(String t) {
        TextView tv = crearTexto(t.toUpperCase(Locale.ROOT), Color.rgb(120, 180, 255), 15);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setPadding(0, dp(20), 0, dp(4));
        lista.addView(tv);
    }

    private void texto(String t, int color, int size) { lista.addView(crearTexto(t, color, size)); }

    private void ok(String t) { linea("✔ " + t, VERDE, false); }

    private void linea(String t, int color, boolean contar) {
        if (contar) { if (color == ROJO) rojos++; else if (color == AMARILLO) amarillos++; }
        TextView tv = crearTexto(t, color, 15);
        tv.setPadding(0, dp(4), 0, dp(4));
        lista.addView(tv);
    }

    private void item(String pkg, String t, int color, boolean contar) {
        if (contar || color == ROJO) { if (color == ROJO) rojos++; else amarillos++; }
        else if (color == AMARILLO) amarillos++;
        TextView tv = crearTexto((color == ROJO ? "✖ " : color == AMARILLO ? "! " : "✔ ") + t + "\n   (" + pkg + ")", color, 15);
        tv.setPadding(dp(8), dp(8), dp(8), dp(8));
        tv.setBackgroundColor(Color.rgb(30, 30, 40));
        tv.setOnClickListener(v -> abrir(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + pkg)), Settings.ACTION_APPLICATION_SETTINGS));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(6);
        lista.addView(tv, lp);
    }

    private TextView crearTexto(String t, int color, int size) {
        TextView tv = new TextView(this);
        tv.setText(t);
        tv.setTextColor(color);
        tv.setTextSize(size);
        tv.setGravity(Gravity.START);
        return tv;
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
