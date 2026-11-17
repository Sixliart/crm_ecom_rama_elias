$env:JAVA_HOME = [Environment]::GetEnvironmentVariable("JAVA_HOME","Machine")

$env:JAVA_HOME                                        
C:\Program Files\Java\jdk-21.0.12

$env:Path = [Environment]::GetEnvironmentVariable("Path","Machine") + ";" + [Environment]::GetEnvironmentVariable("Path","User")

mvn -v                                                



cd backend-core
mvn clean compile
mvn spring-boot:run

cd frontend-web
npm start

# CREDENCIALES DE ACCESO
# Backend: http://localhost:8080
# Frontend: http://localhost:4200
# Email: superadmin@saas.com
# Password: admin123

Email: usuario@acmecorp.com
Password: acmecorp
Rol: ROLE_ADMIN_EMPRESA

Email: admin@dismac.com
Password: acmecorp
Rol: ROLE_ADMIN_EMPRESA (Tenant DISMAC)
