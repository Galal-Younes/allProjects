#!/usr/bin/env bash
# ============================================================
#  run.sh - كومبايل وتشغيل المشروع على لينكس / ماك
#  الاستخدام:  bash run.sh
# ============================================================
set -e
cd "$(dirname "$0")"

JAR="lib/mssql-jdbc-13.6.3.jre11.jar:lib/flatlaf-3.5.4.jar"

if ! command -v javac >/dev/null 2>&1; then
    echo "[خطأ] javac مش موجود. نزّل JDK 11 أو أحدث وحطه على الـPATH."
    exit 1
fi

mkdir -p out

echo "بيتم الكومبايل..."
javac --release 11 -encoding UTF-8 -cp "$JAR" -d out src/*.java

echo "بيتم التشغيل..."
java -cp "out:$JAR" LoginFrame
