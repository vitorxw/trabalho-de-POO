@echo off
rem Compila e abre o programa sem o NetBeans. Precisa do JDK 8 ou mais novo.
rem Uso: rodar-windows.bat            abre a janela
rem      rodar-windows.bat terminal   versao de terminal
rem      rodar-windows.bat testes     roda a classe Testes
chcp 65001 > nul
cd /d "%~dp0"
rem Procura o javac: primeiro no PATH, depois no JAVA_HOME, depois nas pastas comuns de instalacao.
where javac > nul 2> nul
if errorlevel 1 if defined JAVA_HOME if exist "%JAVA_HOME%\bin\javac.exe" set "PATH=%JAVA_HOME%\bin;%PATH%"
where javac > nul 2> nul
if errorlevel 1 for /d %%D in ("%ProgramFiles%\Java\jdk*" "%ProgramFiles%\Eclipse Adoptium\jdk*" "%ProgramFiles%\Microsoft\jdk*" "%ProgramFiles%\Amazon Corretto\jdk*" "%ProgramFiles%\Zulu\zulu*" "%ProgramFiles%\BellSoft\LibericaJDK*") do if exist "%%~D\bin\javac.exe" set "JDKBIN=%%~D\bin"
if defined JDKBIN set "PATH=%JDKBIN%;%PATH%"
where javac > nul 2> nul
if errorlevel 1 (
  echo Nao encontrei o javac. Instale o JDK 8 ou mais novo, por exemplo o Eclipse Temurin, e tente de novo.
  pause
  exit /b 1
)
if not exist out mkdir out
rem -source 8 -target 8: o programa compilado roda em qualquer Java do 8 em diante.
javac -encoding UTF-8 -source 8 -target 8 -Xlint:-options -d out src\main\java\missaotello\*.java
if errorlevel 1 (
  echo A compilacao falhou. Veja as mensagens acima.
  pause
  exit /b 1
)
if /i "%~1"=="terminal" (
  java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp out missaotello.Main
) else if /i "%~1"=="testes" (
  java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp out missaotello.Testes
) else (
  java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp out missaotello.TelaMissao
)
pause
