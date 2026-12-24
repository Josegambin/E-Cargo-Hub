# Estrategia de pruebas — E-Cargo Hub

Este documento describe cómo se verifican actualmente el backend, la API desplegada
y el frontend de E-Cargo Hub.

## 1. Niveles de prueba

| Nivel | Tecnología | Objetivo |
|---|---|---|
| Unitarias | JUnit 5 + Mockito | Reglas de negocio, mappers, servicios y casos de error |
| E2E API | JUnit 5 + Rest Assured + Docker Compose | API real con PostgreSQL, Kafka, Redis y Keycloak |
| Frontend | Jasmine + Karma | Componentes y facades Angular |

La suite E2E no sustituye los tests unitarios. Los unitarios comprueban clases
aisladas; la suite E2E comprueba que varias partes reales funcionan juntas.

## 2. Tests unitarios del backend

Desde `backend-java/E-Cargo-Hub`:

```bash
./mvnw test
```

En Windows:

```powershell
.\mvnw.cmd test
```

La suite actual contiene 202 tests. JaCoCo genera el informe de cobertura en
`target/site/jacoco/index.html`.

## 3. Pruebas E2E del backend

Las pruebas E2E utilizan:

- **JUnit 5** para definir y ejecutar los casos.
- **Rest Assured 4.5.1** para enviar peticiones HTTP y validar respuestas JSON.
- **Maven Failsafe** mediante el perfil `e2e`.
- **Docker Compose** para levantar un stack aislado.

El archivo de infraestructura es:

```text
infrastructure/docker-compose.e2e.yml
```

El stack E2E contiene PostgreSQL/PostGIS, Kafka, Redis, Keycloak, un mock
GraphHopper y el backend construido desde su `Dockerfile`.

### 3.1. Requisitos

- Docker Desktop o Docker Engine.
- `docker compose`.
- Java 21.
- Puertos locales disponibles: 15432, 16379, 18081, 18180, 19092 y 18089.

### 3.2. Ejecutar

Desde `backend-java/E-Cargo-Hub`:

```bash
./mvnw -Pe2e verify
```

En Windows:

```powershell
.\mvnw.cmd -Pe2e verify
```

El perfil `e2e` activa `maven-failsafe-plugin`. Maven ejecuta primero los tests
unitarios con Surefire y después `BackendE2E` con Failsafe.

### 3.3. Qué se prueba

La clase `BackendE2E` contiene seis casos:

1. Healthcheck y publicación de OpenAPI.
2. `VIEWER` puede leer pero no escribir.
3. `ADMIN` puede crear, consultar, actualizar y eliminar vehículos/rutas.
4. Datos inválidos producen `400 Bad Request`.
5. Flujo completo `START -> PAUSE -> RESUME -> STOP`.
6. Vinculación de dispositivo y consulta de estado con token propio.

El flujo de simulación verifica el paso por el backend real, PostgreSQL, Kafka,
Redis, GraphHopper mock y el estado persistido.

### 3.4. Preparación de identidad

La suite crea dinámicamente su propio realm de prueba:

- realm `e-cargo-hub`;
- cliente `ecargo-dashboard-e2e`;
- usuario `e2e-admin` con rol `ADMIN`;
- usuario `e2e-viewer` con rol `VIEWER`.

La configuración de Keycloak se realiza con `HttpClient` nativo. Rest Assured se
utiliza para probar la API del backend.

### 3.5. Aislamiento y limpieza

El compose usa el nombre de proyecto `ecargo-hub-e2e`, puertos distintos de los
servicios de desarrollo y volúmenes temporales. El test elimina el stack con:

```text
docker compose down --volumes --remove-orphans
```

Esto evita que los datos E2E se mezclen con los datos de desarrollo.

## 4. Resultados actuales

- Backend: 202 tests unitarios pasan.
- E2E API: 6 tests pasan.
- Cobertura JaCoCo: 87% de instrucciones.
- Frontend: `npm run build -- --configuration production` compila.

Los mensajes `ERROR` o `WARN` que aparecen durante los tests unitarios pueden ser
intencionados. Muchos tests prueban ramas de error, como Redis no disponible,
Kafka no disponible, JSON mal formado o una respuesta 500.

## 5. Solución de problemas E2E

### El backend no responde

Comprueba los contenedores:

```bash
docker compose -p ecargo-hub-e2e -f infrastructure/docker-compose.e2e.yml ps
docker compose -p ecargo-hub-e2e -f infrastructure/docker-compose.e2e.yml logs backend
```

### Keycloak no responde

Keycloak puede tardar más que los demás servicios. Revisa:

```bash
docker compose -p ecargo-hub-e2e -f infrastructure/docker-compose.e2e.yml logs keycloak
```

### Puertos ocupados

Los puertos E2E son distintos de los de desarrollo. Si alguno está ocupado,
detén el proceso correspondiente o cambia el puerto en
`infrastructure/docker-compose.e2e.yml`.

### Limpiar manualmente

```bash
docker compose -p ecargo-hub-e2e -f infrastructure/docker-compose.e2e.yml down --volumes --remove-orphans
```

## 6. Próximos pasos

- Activar el job frontend en GitHub Actions.
- Añadir pruebas de navegador con Playwright.
- Ejecutar E2E contra un entorno desplegado.
- Añadir pruebas visuales solo después de estabilizar los recorridos principales.
