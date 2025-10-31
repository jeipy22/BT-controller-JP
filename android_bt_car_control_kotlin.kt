# Android Bluetooth RC Car (Kotlin) - Código fuente

Este archivo contiene los archivos clave para una aplicación Android (Kotlin) que se conecta por Bluetooth clásico (SPP) a un módulo HC-06 y envía los comandos: `a` (adelante), `r` (atrás), `i` (izquierda), `d` (derecha), `p` (parar).

La app está diseñada para Android 13 (targetSdk 33). Incluye: interfaz con botones, listado de dispositivos emparejados, permisos en tiempo de ejecución y gestión de socket Bluetooth.

---

## Estructura (archivos incluidos en este texto)

1. app/src/main/AndroidManifest.xml
2. app/build.gradle (snippet)
3. app/src/main/res/layout/activity_main.xml
4. app/src/main/java/com/example/btcar/MainActivity.kt
5. app/src/main/java/com/example/btcar/BluetoothService.kt
6. README: instrucciones rápidas para compilar

---

=== Archivo: app/src/main/AndroidManifest.xml ===

```xml
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    package="com.example.btcar">

    <uses-permission android:name="android.permission.BLUETOOTH" />
    <uses-permission android:name="android.permission.BLUETOOTH_ADMIN" />
    <!-- Para Android 12+ (SDK 31+) -->
    <uses-permission android:name="android.permission.BLUETOOTH_SCAN" />
    <uses-permission android:name="android.permission.BLUETOOTH_CONNECT" />
    <uses-permission android:name="android.permission.BLUETOOTH_ADVERTISE" />
    <!-- En algunos dispositivos es necesaria para operaciones de descubrimiento -->
    <uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" />

    <application
        android:allowBackup="true"
        android:label="BT Car Control"
        android:icon="@mipmap/ic_launcher"
        android:roundIcon="@mipmap/ic_launcher_round"
        android:supportsRtl="true"
        android:theme="@style/Theme.AppCompat.Light.NoActionBar">
        <activity android:name=".MainActivity"
            android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
```

---

=== Archivo: app/build.gradle (module: app) - fragmento clave ===

```gradle
android {
    compileSdk 33

    defaultConfig {
        applicationId "com.example.btcar"
        minSdk 21
        targetSdk 33
        versionCode 1
        versionName "1.0"
    }

    compileOptions {
        sourceCompatibility JavaVersion.VERSION_11
        targetCompatibility JavaVersion.VERSION_11
    }

    kotlinOptions {
        jvmTarget = "11"
    }
}

dependencies {
    implementation "org.jetbrains.kotlin:kotlin-stdlib:1.8.0"
    implementation 'androidx.appcompat:appcompat:1.6.1'
    implementation 'com.google.android.material:material:1.9.0'
}
```

---

=== Archivo: app/src/main/res/layout/activity_main.xml ===

```xml
<?xml version="1.0" encoding="utf-8"?>
<LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
    android:orientation="vertical"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:padding="16dp">

    <TextView
        android:id="@+id/tvStatus"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:text="Estado: No conectado"
        android:textSize="16sp"
        android:padding="8dp"/>

    <Spinner
        android:id="@+id/spinnerDevices"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"/>

    <Button
        android:id="@+id/btnConnect"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:text="Conectar"/>

    <Space android:layout_width="match_parent" android:layout_height="12dp"/>

    <LinearLayout
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:orientation="horizontal"
        android:gravity="center">

        <Button
            android:id="@+id/btnForward"
            android:layout_width="0dp"
            android:layout_height="wrap_content"
            android:layout_weight="1"
            android:text="▲ Adelante" />
    </LinearLayout>

    <LinearLayout
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:orientation="horizontal"
        android:gravity="center"
        android:layout_marginTop="8dp">

        <Button
            android:id="@+id/btnLeft"
            android:layout_width="0dp"
            android:layout_height="wrap_content"
            android:layout_weight="1"
            android:text="◀ Izquierda" />

        <Button
            android:id="@+id/btnStop"
            android:layout_width="0dp"
            android:layout_height="wrap_content"
            android:layout_weight="1"
            android:text="■ Parar" />

        <Button
            android:id="@+id/btnRight"
            android:layout_width="0dp"
            android:layout_height="wrap_content"
            android:layout_weight="1"
            android:text="Derecha ▶" />
    </LinearLayout>

    <LinearLayout
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:orientation="horizontal"
        android:gravity="center"
        android:layout_marginTop="8dp">

        <Button
            android:id="@+id/btnBackward"
            android:layout_width="0dp"
            android:layout_height="wrap_content"
            android:layout_weight="1"
            android:text="▼ Atrás" />
    </LinearLayout>

</LinearLayout>
```

---

=== Archivo: app/src/main/java/com/example/btcar/BluetoothService.kt ===

```kotlin
package com.example.btcar

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.util.Log
import java.io.IOException
import java.io.OutputStream
import java.util.UUID

class BluetoothService(private val device: BluetoothDevice) {
    companion object {
        // UUID SPP
        val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    }

    private var socket: BluetoothSocket? = null
    private var outStream: OutputStream? = null

    fun connect(): Boolean {
        try {
            socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
            BluetoothAdapter.getDefaultAdapter().cancelDiscovery()
            socket?.connect()
            outStream = socket?.outputStream
            return true
        } catch (e: IOException) {
            Log.e("BTService", "Connect error", e)
            try { socket?.close() } catch (_: Exception) {}
            return false
        }
    }

    fun sendChar(c: Char): Boolean {
        return try {
            outStream?.write(c.toString().toByteArray())
            outStream?.flush()
            true
        } catch (e: IOException) {
            Log.e("BTService", "Send error", e)
            false
        }
    }

    fun close() {
        try { socket?.close() } catch (_: Exception) {}
    }
}
```

---

=== Archivo: app/src/main/java/com/example/btcar/MainActivity.kt ===

```kotlin
package com.example.btcar

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.util.ArrayList
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {
    private lateinit var tvStatus: TextView
    private lateinit var spinner: Spinner
    private lateinit var btnConnect: Button

    private lateinit var btnForward: Button
    private lateinit var btnLeft: Button
    private lateinit var btnStop: Button
    private lateinit var btnRight: Button
    private lateinit var btnBackward: Button

    private var btAdapter: BluetoothAdapter? = null
    private var devicesList: MutableList<BluetoothDevice> = ArrayList()
    private var btService: BluetoothService? = null

    private val permissions = mutableListOf<String>().apply {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(Manifest.permission.BLUETOOTH_SCAN)
            add(Manifest.permission.BLUETOOTH_CONNECT)
            add(Manifest.permission.BLUETOOTH_ADVERTISE)
        } else {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }.toTypedArray()

    private val requestPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        // no-op: we check permissions later
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvStatus = findViewById(R.id.tvStatus)
        spinner = findViewById(R.id.spinnerDevices)
        btnConnect = findViewById(R.id.btnConnect)

        btnForward = findViewById(R.id.btnForward)
        btnLeft = findViewById(R.id.btnLeft)
        btnStop = findViewById(R.id.btnStop)
        btnRight = findViewById(R.id.btnRight)
        btnBackward = findViewById(R.id.btnBackward)

        btAdapter = BluetoothAdapter.getDefaultAdapter()
        if (btAdapter == null) {
            Toast.makeText(this, "Bluetooth no disponible", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        // Solicitar permisos
        requestPermissionsIfNeeded()

        btnConnect.setOnClickListener { connectToSelectedDevice() }

        btnForward.setOnClickListener { sendCmd('a') }
        btnLeft.setOnClickListener { sendCmd('i') }
        btnStop.setOnClickListener { sendCmd('p') }
        btnRight.setOnClickListener { sendCmd('d') }
        btnBackward.setOnClickListener { sendCmd('r') }

        loadPairedDevices()
    }

    private fun requestPermissionsIfNeeded() {
        val toRequest = permissions.filter { perm ->
            ContextCompat.checkSelfPermission(this, perm) != PackageManager.PERMISSION_GRANTED
        }
        if (toRequest.isNotEmpty()) {
            requestPermissionsLauncher.launch(toRequest.toTypedArray())
        }
    }

    private fun loadPairedDevices() {
        devicesList.clear()
        val paired = btAdapter?.bondedDevices
        val names = ArrayList<String>()
        paired?.forEach { d ->
            devicesList.add(d)
            names.add(d.name + "\n" + d.address)
        }
        if (names.isEmpty()) names.add("(No hay dispositivos emparejados)")
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, names)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinner.adapter = adapter
    }

    private fun connectToSelectedDevice() {
        if (spinner.selectedItem == null || devicesList.isEmpty()) {
            Toast.makeText(this, "Selecciona un dispositivo emparejado", Toast.LENGTH_SHORT).show()
            return
        }
        val idx = spinner.selectedItemPosition
        val device = devicesList[idx]
        tvStatus.text = "Conectando a ${device.name}..."

        thread {
            val service = BluetoothService(device)
            val ok = service.connect()
            runOnUiThread {
                if (ok) {
                    btService = service
                    tvStatus.text = "Conectado a ${device.name}"
                } else {
                    tvStatus.text = "Error al conectar"
                    Toast.makeText(this, "No se pudo conectar al dispositivo", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun sendCmd(c: Char) {
        val svc = btService
        if (svc == null) {
            Toast.makeText(this, "No conectado", Toast.LENGTH_SHORT).show()
            return
        }
        thread {
            val ok = svc.sendChar(c)
            runOnUiThread {
                if (!ok) {
                    Toast.makeText(this, "Error enviando comando", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        btService?.close()
    }
}
```

---

## README: instrucciones rápidas para compilar

1. Abre Android Studio (2022+ recomendado).  
2. Crea un nuevo proyecto "Empty Activity" (Kotlin) con package `com.example.btcar` y reemplaza los archivos con los contenidos de arriba.  
3. Ajusta `minSdk` si es necesario (recomendado `minSdk 21`).  
4. Asegúrate de tener en tu `build.gradle` versiones compatibles de Kotlin y dependencias.  
5. Conecta un dispositivo Android (o emulador con soporte Bluetooth es difícil) y ejecuta la app.  

---

### Notas importantes
- El app usa Bluetooth Classic (SPP) con UUID `00001101-0000-1000-8000-00805F9B34FB`, que es compatible con HC-06.  
- En Android 12+ necesitas solicitar permisos `BLUETOOTH_SCAN` y `BLUETOOTH_CONNECT` en tiempo de ejecución.  
- El emulador normalmente no soporta Bluetooth; prueba en un teléfono real.  

Si quieres, puedo:
- Generarte un archivo `.apk` listo para instalar (te indico cómo instalarlo), o
- Ajustar la app para que envíe caracteres distintos (por ejemplo `F/B/L/R/S`) en vez de `a/r/i/d/p`, o
- Añadir soporte para mantener presionado un botón para movimiento continuo.

Dime qué prefieres y lo preparo.
---

### Instrucciones para generar el APK (release) localmente

**Nota importante:** no puedo compilar el APK directamente desde aquí. En cambio, el proyecto en el lienzo ya contiene todo el código fuente. Sigue estos pasos en tu máquina (o en una VM/CI) para compilar el `.apk` listo para instalar en tu Android 13.

#### Requisitos en tu PC
1. Instala **Android Studio** (recomendado) o al menos el SDK y `command-line tools` con Gradle.  
2. Java JDK 11 o superior.
3. Asegúrate de que el proyecto use Gradle wrapper (`gradlew`). Si no lo tiene, en Android Studio selecciona "File > New > Import Project" y sincroniza para generar el wrapper.

#### 1) Preparar el signing (opcional pero recomendado)
Para generar un APK *instalable en cualquier dispositivo* deberías firmarlo. Puedes crear un keystore así:

```bash
keytool -genkey -v -keystore my-release-key.jks -alias btcarkey -keyalg RSA -keysize 2048 -validity 10000
```

Guarda la contraseña y alias. Luego agrega la configuración de signing en `app/build.gradle` (release):

```gradle
android {
  signingConfigs {
    release {
      storeFile file("/ruta/a/my-release-key.jks")
      storePassword "tu_store_password"
      keyAlias "btcarkey"
      keyPassword "tu_key_password"
    }
  }
  buildTypes {
    release {
      signingConfig signingConfigs.release
      minifyEnabled false
      proguardFiles getDefaultProguardFile('proguard-android-optimize.txt'), 'proguard-rules.pro'
    }
  }
}
```

> Si no quieres firmarlo ahora, puedes compilar un APK **sin firmar** y luego usar `apksigner` para firmarlo manualmente.

#### 2) Compilar release APK
En la carpeta raíz del proyecto (donde está `gradlew`):

Linux / macOS:
```bash
./gradlew assembleRelease
```
Windows:
```powershell
gradlew assembleRelease
```

El APK firmado (si configuraste signing) aparecerá en:
```
app/build/outputs/apk/release/app-release.apk
```

Si no configuraste signing y obtuviste un `app-release-unsigned.apk`, fírmalo con `apksigner`:

```bash
# ejemplo
apksigner sign --ks my-release-key.jks --out app-release-signed.apk app-release-unsigned.apk
```

`apksigner` viene con el Android SDK build tools; asegúrate de tenerlo en tu PATH o usa la ruta completa.

#### 3) Instalar el APK en tu teléfono Android 13
1. Activa instalación de apps desde fuentes desconocidas para la app que uses (Files, Chrome o un gestor de archivos).  
2. Copia `app-release.apk` al móvil y ábrelo, o usa `adb`:

```bash
adb install -r app-release.apk
```

---

### Opción alternativa: compilar en GitHub Actions (automático)
Si quieres que yo prepare un `workflow` de GitHub Actions que compile el APK cada vez que subas el proyecto a un repo, puedo añadirlo. Aquí tienes un ejemplo que puedes añadir como `.github/workflows/android-build.yml`:

```yaml
name: Android CI
on:
  push:
    branches: [ main ]

jobs:
  build:
    runs-on: ubuntu-latest
    steps:
    - uses: actions/checkout@v4
    - name: Set up JDK 11
      uses: actions/setup-java@v4
      with:
        distribution: 'temurin'
        java-version: '11'
    - name: Grant execute permission for gradlew
      run: chmod +x ./gradlew
    - name: Build Release APK
      run: ./gradlew assembleRelease --no-daemon
    - name: Upload artifact
      uses: actions/upload-artifact@v4
      with:
        name: app-release-apk
        path: app/build/outputs/apk/release/*.apk
```

Con esto, al hacer push el workflow generará el APK y lo dejará disponible en la pestaña _Actions → run → Artifacts_.

---

Si quieres, puedo:
- Añadir el `gradle wrapper` y scripts necesarios dentro del proyecto del lienzo (te lo dejaría listo para `./gradlew assembleRelease`); o
- Crear el archivo `android-build.yml` en el canvas para que solo lo pegues en `.github/workflows/`; o
- Guiarte paso a paso en tu máquina para ejecutar los comandos y resolver errores.

Dime cuál prefieres y lo hago ahora en el proyecto del canvas.
