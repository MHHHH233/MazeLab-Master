@echo off
setlocal
if not defined JAVA_HOME (
    if exist "%USERPROFILE%\.jdks\jdk-17.0.21+9" (
        set "JAVA_HOME=%USERPROFILE%\.jdks\jdk-17.0.21+9"
    )
)
if exist "%JAVA_HOME%\bin" (
    set "PATH=%JAVA_HOME%\bin;%PATH%"
)
if exist "%USERPROFILE%\.maven\apache-maven-3.9.6\bin\mvn.cmd" (
    call "%USERPROFILE%\.maven\apache-maven-3.9.6\bin\mvn.cmd" %*
) else (
    call mvn %*
)
