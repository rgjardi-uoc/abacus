# Abacus

Abacus es una aplicación web desarrollada por Rubén García Jardí como entrega del TFG de Ingeniería Informática en la Universitat Oberta de Catalunya.
Permite calcular cuánto cuesta la plantilla al año y comprobar si hay margen para subir sueldos o contratar a alguien.

## Arrancar la demo

La demo requiere Docker Desktop con contenedores Linux y Docker Compose.

Ejecutar el siguiente comando desde la raíz del repositorio.

```sh
docker compose up --build --wait
```

Abrir [localhost:8080](http://localhost:8080) e iniciar sesión con una de las cuentas de prueba.

| Usuario | Contraseña | Permisos |
| --- | --- | --- |
| `rrhh` | `rrhhrrhhrrhh` | Gestionar la plantilla, los presupuestos y los escenarios. |
| `admin` | `adminadminadmin` | Además de los permisos de RRHH, gestionar usuarios y configurar la cotización. |

También se admite el correo como identificador (`rrhh@abacus.test` o `admin@abacus.test`). Para probar la reactivación de cuentas, entrar en **Administración** y activar `rrhh.inactivo`. Su contraseña es la misma que la de `rrhh`.

> **IMPORTANTE: Al detener PostgreSQL se pierden los cambios.** 

Para cerrar la demo, ejecutar `docker compose down`. Para volver a iniciarla con los datos de ejemplo, ejecutar `docker compose up --wait`.

## Probar el comparador

1. Abrir **Comparador** y seleccionar **2028 - Presupuesto inicial**.
2. Marcar los diferentes escenarios y pulsar **Comparar escenarios**.

El presupuesto tiene un límite de **420.000 €** y una cotización del **30 %**.

| Opción | Qué cambia | Coste anual | Margen |
| --- | --- | ---: | ---: |
| Presupuesto inicial | Sin ajustes | 375.635,00 € | 44.365,00 € |
| Subida salarial del 3 % | Subida general desde enero | 386.192,30 € | 33.807,70 € |
| Refuerzo de plantilla | Dos contrataciones, en marzo y julio | 435.976,67 € | **−15.976,67 €** |
| Reorganización del equipo | Ampliación de jornada y baja en octubre | 375.066,77 € | 44.933,23 € |
| Plan combinado | Subida, cambio de jornada, contratación y baja | 402.167,13 € | 17.832,87 € |

Solo **Refuerzo de plantilla** supera el límite. Para consultar el desglose por mes y departamento, abrimos el detalle de cada alternativa en **Escenarios**.

## Cómo funciona

La demo incluye algunos departamentos y empleados precargados. **Inicio** muestra cuántos están activos hoy. Los importes corresponden al presupuesto del ejercicio actual.

El presupuesto incluye a quienes trabajan al menos un día del año y conserva los salarios, las jornadas y la cotización vigentes en el momento de su creación. De esta información se genera una foto o snapshot. 

Los escenarios trabajan sobre esa foto del presupuesto y solo guardan los ajustes. Esto permite probar cambios sin tocar la plantilla ni el presupuesto original.

El comparador admite escenarios de distintos presupuestos del mismo año para poder comparar como afectan los cambios en distintos.

- La **diferencia** es el coste del escenario menos el coste del presupuesto de referencia.
- El **margen** es el límite del presupuesto de origen menos el coste del escenario. Se mantiene al cambiar la referencia.

<details>
<summary>Reglas de los ajustes y cálculo de costes</summary>

Cada escenario admite una subida general sobre el salario base de la plantilla original. Quedan fuera los complementos y las contrataciones simuladas.

Las bajas y los cambios de jornada solo se aplican a empleados del presupuesto, dentro del ejercicio y de su periodo de actividad. Se admite un ajuste individual por persona y día, incluso si coincide con la subida general.

El cálculo parte del salario y los complementos a jornada completa.

```text
base mensual = (salario anual + complementos anuales) / 12
coste mensual = base mensual x (jornada / 100) x (1 + cotización / 100)
                x (días activos del mes / días naturales del mes)
```

Se incluyen tanto el día de incorporación como el de baja. El coste anual por persona se redondea a dos decimales con `HALF_UP`. Los céntimos pendientes se asignan a los meses con mayor resto para que los desgloses cuadren.

Con 30.000 € de salario, 2.000 € de complementos y un 30 % de cotización, el coste anual es de **41.600 €** a jornada completa y **20.800 €** a media jornada.

</details>

## Estructura del proyecto

La interfaz usa Vue (`frontend/`). El backend se divide en cuatro servicios de Spring Boot 3.5.16, cada uno con su propia base de datos PostgreSQL. Se comunican por HTTP.

| Servicio | Función | Rutas principales | Puerto y estado |
| --- | --- | --- | --- |
| `backend/users/` | Cuentas, permisos y sesiones | `/api/users/login`, `/api/admin/users` | [8081](http://localhost:8081/actuator/health/readiness) |
| `backend/workforce/` | Departamentos y empleados | `/api/workforce/departments`, `/api/workforce/employees` | [8082](http://localhost:8082/actuator/health/readiness) |
| `backend/budget/` | Presupuestos, costes y cotización | `/api/budgets`, `/api/admin/cost-settings` | [8083](http://localhost:8083/actuator/health/readiness) |
| `backend/scenario/` | Simulaciones y comparador | `/api/scenarios`, `/api/scenarios/compare` | [8084](http://localhost:8084/actuator/health/readiness) |

<details>
<summary>Configuración, migraciones y sesiones</summary>


El script de `infra/` crea las bases, los roles y los permisos. Flyway crea las tablas y carga los ejemplos desde `src/main/resources/db/migration`. Cada servicio numera sus migraciones por separado. Si PostgreSQL se reinicia por separado, hay reiniciar también los cuatro servicios para que Flyway reconstruya el esquema.

Compose proporciona `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` e `INTERNAL_AUTH_TOKEN` a todos los servicios. Users recibe además `JWT_SECRET` y `AUTH_TOKEN_TTL`. Los otros tres usan `AUTH_INTROSPECTION_URL`. Budget y Scenario necesitan `WORKFORCE_BASE_URL`, y Scenario también usa `BUDGET_BASE_URL`.

Las cuentas nuevas tienen el rol RRHH por defecto. Users firma los JWT y valida las sesiones en cada petición protegida. Las sesiones duran 30 minutos por defecto y se revocan al cambiar de rol o al desactivar la cuenta. Siempre debe quedar un administrador activo.

</details>

## Compilación y pruebas

Para compilar en local, instalar JDK 17 y Node.js 24. El repositorio incluye Gradle Wrapper 8.14.8. Para las pruebas de integración con Testcontainers y PostgreSQL 17, mantener Docker en ejecución.

| Desde la raíz del repositorio | Windows (PowerShell) | Linux o macOS |
| --- | --- | --- |
| Compilar y probar el backend | `.\gradlew.bat --no-daemon build` | `sh ./gradlew --no-daemon build` |
| Instalar dependencias del frontend | `npm.cmd --prefix frontend ci` | `npm --prefix frontend ci` |
| Probar el frontend | `npm.cmd --prefix frontend test` | `npm --prefix frontend test` |
| Compilar el frontend | `npm.cmd --prefix frontend run build` | `npm --prefix frontend run build` |

La entrega incluye **416 pruebas de backend** (280 unitarias y 136 de integración) y **73 de frontend** (41 con Node y 32 con Vitest).

<details>
<summary>Verificaciones manuales, cobertura e integración continua</summary>

Para generar los informes de cobertura, se peuden ejecutar los siguientes comandos.

```powershell
.\gradlew.bat test jacocoTestReport
npm.cmd --prefix frontend run test:coverage
```

Integración contínua: 

[GitHub Actions](https://github.com/rgjardi-uoc/abacus/actions) ejecuta las pruebas, compila el proyecto y construye las cinco imágenes Docker en los pushes.
SonarQube Cloud analiza los pushes y las ejecuciones manuales en `develop`, además de las PR del propio repositorio dirigidas a esa rama. El umbral de cobertura del código nuevo es del 80 %.

</details>
