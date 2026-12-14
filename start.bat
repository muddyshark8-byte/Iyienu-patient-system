@echo off
cd /d C:\Projects\patientsystem
set "JAVA_HOME=C:\Program Files\Java\jdk-25.0.4.1"
call mvnw.cmd spring-boot:run
