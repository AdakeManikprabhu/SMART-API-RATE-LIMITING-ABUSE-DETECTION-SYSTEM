@REM ----------------------------------------------------------------------------
@REM Apache Maven Wrapper startup batch script, version 3.2.0
@REM ----------------------------------------------------------------------------
@IF "%__MVNW_ARG0%"=="" (
  @SET "__MVNW_ARG0=%~0"
)
@SET "__MVNW_SCRIPT_DIR=%~dp0"
@IF "%__MVNW_SCRIPT_DIR:~-1%"=="\" (
  @SET "__MVNW_SCRIPT_DIR=%__MVNW_SCRIPT_DIR:~0,-1%"
)

@SET "MAVEN_PROJECTBASEDIR=%__MVNW_SCRIPT_DIR%"
@IF NOT "%MAVEN_PROJECTBASEDIR%"=="" GOTO WCK_STARTED
@SET "MAVEN_PROJECTBASEDIR=%CD%"
:WCK_STARTED

@SET "WRAPPER_JAR=%MAVEN_PROJECTBASEDIR%\.mvn\wrapper\maven-wrapper.jar"
@SET "WRAPPER_PROPERTIES=%MAVEN_PROJECTBASEDIR%\.mvn\wrapper\maven-wrapper.properties"

@IF EXIST "%WRAPPER_JAR%" GOTO RUN_WRAPPER

@SET "JAVA_EXE=java.exe"
@IF NOT "%JAVA_HOME%"=="" SET "JAVA_EXE=%JAVA_HOME%\bin\java.exe"

"%JAVA_EXE%" -Dmaven.multiModuleProjectDirectory="%MAVEN_PROJECTBASEDIR%" -jar "%MAVEN_PROJECTBASEDIR%\.mvn\wrapper\maven-wrapper-downloader.jar" 2>NUL
@IF %ERRORLEVEL%==0 GOTO RUN_WRAPPER

@REM Downloader failed, try powershell
powershell -Command "& {[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12; (New-Object Net.WebClient).DownloadFile('https://repo.maven.apache.org/maven2/org/apache/maven/wrapper/maven-wrapper/3.2.0/maven-wrapper-3.2.0.jar', '%WRAPPER_JAR%')}"

:RUN_WRAPPER
@SET "JAVA_EXE=java.exe"
@IF NOT "%JAVA_HOME%"=="" SET "JAVA_EXE=%JAVA_HOME%\bin\java.exe"

"%JAVA_EXE%" -jar "%WRAPPER_JAR%" %*
