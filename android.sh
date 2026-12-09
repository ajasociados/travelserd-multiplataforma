#!/bin/zsh
# TravelsERD para Android.
#   ./android.sh            versión final: deja dist/TravelsERD.apk y la instala en el teléfono (por cable o por Wi-Fi)
#   ./android.sh emulador   versión de prueba en el emulador
set -e
here=${0:A:h}
python3 "$here/Herramientas/traducciones.py" >/dev/null
cd "$here/Android"
export JAVA_HOME=~/Library/Android/jdk/Contents/Home ANDROID_HOME=~/Library/Android/sdk
ADB=$ANDROID_HOME/platform-tools/adb
out=$HOME/Library/Developer/TravelsERD-Multiplataforma-Android/app/outputs/apk
if [[ "$1" == "play" ]]; then
  ./gradlew -q bundleRelease
  mkdir -p "$here/dist" && cp "$HOME/Library/Developer/TravelsERD-Multiplataforma-Android/app/outputs/bundle/release/app-release.aab" "$here/dist/TravelsERD-3.5.aab"
  echo "AAB: dist/TravelsERD-3.5.aab"
  exit
fi
if [[ "$1" == "emulador" ]]; then
  ./gradlew -q assembleDebug
  $ADB -e install -r $out/debug/app-debug.apk
  $ADB -e shell am start -n rd.ajasociados.travelserd/.MainActivity
else
  ./gradlew -q assembleRelease
  mkdir -p "$here/dist" && cp $out/release/app-release.apk "$here/dist/TravelsERD.apk"
  echo "APK: dist/TravelsERD.apk"
  # Teléfono por cable o por Wi-Fi (usa transport_id para evitar problemas con espacios en nombres mDNS).
  tid=$($ADB devices -l | awk '/ device / && $1 !~ /^emulator-/ {for(i=1;i<=NF;i++) if($i ~ /^transport_id:/) {sub("transport_id:","",$i); print $i; exit}}')
  if [[ -n "$tid" ]]; then
    $ADB -t "$tid" install -r $out/release/app-release.apk && echo "Instalada en el teléfono."
  else
    echo "No encontré el teléfono. Activa Ajustes › Opciones de desarrollador › Depuración inalámbrica (mismo Wi-Fi que la Mac) o conéctalo por cable."
  fi
fi
