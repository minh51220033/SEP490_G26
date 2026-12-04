@echo off
chcp 65001 >nul
set "MYSQL_JAR=%USERPROFILE%\.m2\repository\com\mysql\mysql-connector-j\8.1.0\mysql-connector-j-8.1.0.jar"
if not exist "%MYSQL_JAR%" (
  for /f "delims=" %%F in ('dir /b /s "%USERPROFILE%\.m2\repository\com\mysql\mysql-connector-j\*.jar" 2^>nul') do (
    echo "%%F" | findstr /v "sources javadoc" >nul && set "MYSQL_JAR=%%F"
  )
)
java -Dfile.encoding=UTF-8 -cp "%MYSQL_JAR%" database\ResetDbUtf8.java
