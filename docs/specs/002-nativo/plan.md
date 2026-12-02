Estado: aprobado

# Plan 002: nativo

## Notas generales

- Cada tarea deja `./mvnw verify` en verde; las tareas de comportamiento siguen **test primero**.
- T1 a T12 se implementan en la rama `002-nativo`. Después de T5, Gabriel abre su PR como **draft** para que T6 y T7 se comprueben en el CI del PR; después de T12, lo pasa a listo para revisar. T12 es la última tarea con cambios de la rama y deja el proyecto en `0.1.0`.
- Antes de T9, Gabriel crea `gchaldu/homebrew-tap` y guarda su secret: el dry-run de JReleaser valida la configuración con `JRELEASER_GITHUB_TOKEN` y necesita `JRELEASER_HOMEBREW_GITHUB_TOKEN` para ensayar también el tap, aunque no publica nada. El agente no crea el tap ni configura secrets.
- T13 a T15 son verificaciones posteriores al merge y no modifican archivos. Gabriel mergea el PR y crea y sube el tag; el agente no hace esas operaciones de git.
- Después de T15, Gabriel crea la rama `002-nativo-cierre` desde `main` para marcar T13, T14 y T15 con `[x]` y sumar la bitácora 002, y la mergea con su propio PR. Nunca hay commits directos en `main`.
- La versión literal se mantiene únicamente en `<version>` del `pom.xml`; workflows, recursos y configuración de JReleaser la interpolan.

## Tareas

- [ ] T1: Mostrar la ayuda cuando no hay argumentos
  - Archivos: `src/main/java/io/github/gchaldu/cli/GchalduCommand.java`, `src/test/java/io/github/gchaldu/cli/GchalduCommandHelpTest.java`.
  - Cambio: agregar primero un test `C1` que ejecute `GchalduCommand.newCommandLine().execute()` sin argumentos y verifique ayuda en castellano, código `0` y ausencia de error. Luego implementar `Callable<Integer>`, inyectar `CommandSpec` con `@Spec` y devolver `ExitCode.OK` después de escribir el uso con el `PrintWriter` configurado.
  - Test: `./mvnw test -Dtest=GchalduCommandHelpTest`, `./mvnw verify` y `java -jar target/gchaldu.jar`; el jar produce el mismo resultado, con código `0` y sin stack trace.
  - Criterios: **C1**, **C3** (regresión de `--help`).

- [ ] T2: Describir el propósito de la CLI en la ayuda
  - Archivos: `src/main/java/io/github/gchaldu/cli/GchalduCommand.java`, `src/test/java/io/github/gchaldu/cli/GchalduCommandHelpTest.java`, `src/test/java/io/github/gchaldu/cli/GchalduCommandVersionTest.java`, `src/test/java/io/github/gchaldu/cli/GchalduCommandUnknownOptionTest.java`.
  - Cambio: agregar un test `C2` para `Descripción:` y el texto `Configura agentes de código (Claude Code y OpenCode 2) para trabajar en proyectos Java/Spring.`; configurar después `descriptionHeading` y `description` en `@Command`. Actualizar los `@DisplayName` de los tests heredados para que `--version`, `--help` y opción desconocida referencien el **C3** de esta spec, sin cambiar su comportamiento.
  - Test: `./mvnw verify`; ejecutar sobre el jar real sin argumentos y con `--help`, `--version` y `--opcion-desconocida`, verificando C1, C2 y las salidas y códigos `0`, `0` y `2` de C3.
  - Criterios: **C2**, **C3**.

- [ ] T3: Generar la configuración nativa de Picocli
  - Archivos: `pom.xml`.
  - Cambio: declarar `picocli-codegen` con la misma versión de Picocli en `annotationProcessorPaths` de `maven-compiler-plugin` y configurar `-Aproject=${project.groupId}/${project.artifactId}`, sin agregar metadata de reflexión manual.
  - Test: `./mvnw clean verify` con Temurin; comprobar que la configuración generada por Picocli queda en `target/classes/META-INF/native-image/` y dentro de `target/gchaldu.jar`, y que los tests de aceptación siguen pasando sin warnings de Maven.
  - Criterios: **C4** (preparación de Picocli), **C5**.

- [ ] T4: Incluir `app.properties` en la metadata nativa
  - Archivos: `src/main/resources/META-INF/native-image/io.github.gchaldu/gchaldu/reachability-metadata.json`.
  - Cambio: declarar el recurso con el glob `app.properties`, usando la metadata descubierta automáticamente por Native Image y sin opciones experimentales ni copias de la versión.
  - Test: `./mvnw clean verify`; comprobar que la metadata y el `app.properties` filtrado viajan en el jar. La prueba funcional del recurso dentro del binario queda en T5.
  - Criterios: **C4** (recurso embebido), **C11** (versión interpolada).

- [ ] T5: Agregar el perfil Maven `native`, habilitar y validar el binario local
  - Archivos: `pom.xml`, `AGENTS.md`, `opencode.json`.
  - Cambio: configurar `native-maven-plugin` `1.1.20` en el perfil opt-in `native`, con `compile-no-fork` en `package`, `imageName` `gchaldu` y fallback deshabilitado; no activar tests nativos ni modificar el JDK predeterminado. Documentar en `AGENTS.md` el build y la prueba de `target/gchaldu`, y permitir `./target/gchaldu *` en `opencode.json` antes de ejecutar el binario.
  - Test: validar que `opencode.json` sigue siendo JSON válido. En la Mac de Gabriel, `GRAALVM_HOME="$HOME/.sdkman/candidates/java/25.6.5.1-graalce" ./mvnw -Pnative package` debe generar `target/gchaldu`. Ejecutarlo sin argumentos y con `--help`, `--version` y `--opcion-desconocida`, verificando C1, C2 y C3; `--version` debe mostrar la versión del `pom.xml`. Después, con Temurin y sin `GRAALVM_HOME`, `./mvnw verify` debe terminar con `BUILD SUCCESS`, sin `[WARNING]` ni `[ERROR]` de Maven y sin ejecutar Native Image.
  - Criterios: **C4**, **C5**.

- [ ] T6: Evitar ejecuciones duplicadas de CI en pull requests
  - Archivos: `.github/workflows/ci.yml`.
  - Cambio: limitar el trigger `push` a `main` y conservar `pull_request`, sin separar el workflow.
  - Test: `./mvnw verify`; después de que Gabriel actualice el PR, `gh run list --commit <sha> --workflow ci.yml --json databaseId` debe devolver una sola ejecución para ese commit.
  - Criterios: **C6**.

- [ ] T7: Construir y probar binarios nativos en CI
  - Archivos: `.github/workflows/ci.yml`.
  - Cambio: agregar al mismo workflow un job nativo con matriz `macos-latest`, `ubuntu-latest` y `windows-latest`, usando GraalVM Community para JDK 25, `./mvnw -Pnative package` y una prueba de humo con `--version` sobre el ejecutable generado. Mantener la verificación existente con Temurin.
  - Test: `./mvnw verify`; en la ejecución del PR, `gh run view <run-id> --log` debe mostrar los tres builds exitosos y `target/gchaldu --version` o `target/gchaldu.exe --version` con código `0` en cada job. Comprobar además que el job Temurin no ejecuta Native Image ni emite warnings de Maven.
  - Criterios: **C5**, **C7**.

- [ ] T8: Construir los artifacts de release en tags y pull requests
  - Archivos: `.github/workflows/release.yml`.
  - Cambio: crear el workflow con triggers `push` para tags `v<versión>` y `pull_request` limitado con `paths` a `.github/workflows/release.yml` y `jreleaser.yml`. Usar checkout con `fetch-depth: 0` y un job inicial que evalúe la versión mediante `./mvnw help:evaluate -Dexpression=project.version -q -DforceStdout` en ambos modos: solo con un tag valida que coincida con el tag sin `v`; en un PR no valida ningún tag. Los mismos jobs nativos de macOS arm64, Linux x64 y Windows x64 construyen en ambos modos y suben un binario versionado por plataforma como artifact.
  - Test: `./mvnw verify`; en el PR draft, comprobar que modificar el propio workflow dispara la ejecución limitada por `paths` y completa los tres builds. Revisar que la validación del tag sea previa a cualquier build de release, que no se ejecute en PR y que ningún nombre contenga la versión literal.
  - Criterios: **C8** (build de los tres assets), **C11** (validación del tag e interpolación de versión).

- [ ] T9: Ensayar JReleaser en el PR y publicar con tags
  - Archivos: `.github/workflows/release.yml`, `jreleaser.yml`.
  - Cambio: agregar un único job final en Ubuntu que reúna los artifacts y ejecute `jreleaser/release-action@v2` con JReleaser `1.27.0`. Según el evento, el input `with.arguments` usa `full-release --dry-run` en `pull_request` y `full-release` con un tag; el dry-run omite las operaciones remotas y no publica release ni fórmula. Configurar la distribución `FLAT_BINARY`, los assets `gchaldu-<versión>-osx-aarch_64`, `gchaldu-<versión>-linux-x86_64` y `gchaldu-<versión>-windows-x86_64.exe`, y la fórmula multiplataforma para macOS y Linux en `gchaldu/homebrew-tap`. En `pull_request`, pasar a `JRELEASER_PROJECT_VERSION` la versión evaluada del POM sin el sufijo `-SNAPSHOT`, para que el ensayo no sea tratado como snapshot y ejecute el packager de Homebrew con `active: RELEASE` igual que el release real; con un tag, pasar la versión evaluada sin modificarla, ya validada contra el tag. Configurar `JRELEASER_GITHUB_TOKEN` y `JRELEASER_HOMEBREW_GITHUB_TOKEN` también durante el ensayo.
  - Test: `./mvnw verify`; con `gh run view <run-id> --log`, comprobar en el PR los tres builds nativos exitosos y el dry-run de JReleaser sin errores, verificando que el log muestre la ejecución del packager de Homebrew y la generación local de la fórmula con checksums, sin crear un GitHub Release ni modificar el tap. Revisar que solo el modo tag pueda publicar y que la versión no esté duplicada. Las evidencias del release real quedan en T13 y T14.
  - Criterios: **C8**, **C9**, **C11**.

- [ ] T10: Documentar la estrategia de publicación nativa y Homebrew
  - Archivos: `docs/adr/0004-publicacion-nativa-y-homebrew.md`.
  - Cambio: registrar el release por tags desde `main`, el ensayo con dry-run en PRs limitados por `paths`, los artifacts entre jobs, los nombres de los tres binarios, la distribución `FLAT_BINARY`, la fórmula multiplataforma y la separación entre `JRELEASER_GITHUB_TOKEN` y `JRELEASER_HOMEBREW_GITHUB_TOKEN`.
  - Test: `./mvnw verify`; revisar que el ADR coincida con las decisiones 7 a 12 de la spec y con el workflow ensayado en T9, sin introducir una estrategia alternativa.
  - Criterios: **C8**, **C9**, **C11** (documentación de la estrategia; las verificaciones funcionales quedan en T8, T9 y T13 a T15).

- [ ] T11: Completar la regla de vocabulario y la documentación de instalación
  - Archivos: `AGENTS.md`, `README.md`.
  - Cambio: agregar la regla de vocabulario usando «no cumple», «va en contra de» o «no respeta» sin nombrar las palabras reemplazadas. Reemplazar en `README.md` el aviso de que no hay versión instalable por la instalación `brew install gchaldu/tap/gchaldu`, sin repetir la versión literal.
  - Test: `./mvnw verify`; revisar que la regla y el comando de instalación coincidan con la spec. La instalación real se comprueba en T15.
  - Criterios: **C10** (instrucciones de instalación).

- [ ] T12: Fijar `0.1.0` y cerrar la verificación previa al merge
  - Archivos: `pom.xml`.
  - Cambio: reemplazar `0.1.0-SNAPSHOT` por `0.1.0` como último cambio de la rama, sin preparar todavía la versión de la iteración 3.
  - Test: repetir las verificaciones de C1 a C5 sobre jar y binario local; confirmar C6 y C7 en la última ejecución del PR. Con Temurin y sin `GRAALVM_HOME`, `./mvnw verify` debe cumplir C5. Buscar `0.1.0` y `0.1.0-SNAPSHOT` en `pom.xml`, `src`, `.github` y `jreleaser.yml`: el único resultado debe ser `<version>0.1.0</version>` del POM.
  - Criterios: **C1**, **C2**, **C3**, **C4**, **C5**, **C6**, **C7**, **C11** (unicidad previa al merge).

- [ ] T13: Verificar el GitHub Release `v0.1.0` después del merge
  - Archivos: ninguno.
  - Cambio: ninguno. Después del merge, Gabriel crea `v0.1.0` sobre el merge commit de `main` y lo sube; el tap y el secret de Homebrew ya deben estar preparados.
  - Test: esperar el workflow disparado desde ese commit de `main`, revisar con `gh run view <run-id> --log` que la validación del tag pasó antes de construir y publicar, y comprobar con `gh release view v0.1.0 --json tagName,assets` el tag y exactamente los assets `gchaldu-0.1.0-osx-aarch_64`, `gchaldu-0.1.0-linux-x86_64` y `gchaldu-0.1.0-windows-x86_64.exe`.
  - Criterios: **C8**, **C11** (validación del tag después del merge).

- [ ] T14: Verificar la fórmula publicada en el tap
  - Archivos: ninguno.
  - Cambio: ninguno.
  - Test: `gh api repos/gchaldu/homebrew-tap/contents/Formula/gchaldu.rb` debe responder con éxito; el contenido decodificado debe declarar la versión `0.1.0`, los artefactos de macOS arm64 y Linux x64 y sus checksums.
  - Criterios: **C9**.

- [ ] T15: Verificar la instalación con Homebrew
  - Archivos: ninguno.
  - Cambio: ninguno.
  - Test: en la Mac de Gabriel, `brew install gchaldu/tap/gchaldu` debe instalar la CLI; `gchaldu --version` debe mostrar exactamente `gchaldu 0.1.0` y salir con código `0`.
  - Criterios: **C10**.

## Cobertura de criterios

| Criterio | Tareas |
| --- | --- |
| C1 | T1, T5, T12 |
| C2 | T2, T5, T12 |
| C3 | T1, T2, T5, T12 |
| C4 | T3, T4, T5, T12 |
| C5 | T3, T5, T7, T12 |
| C6 | T6, T12 |
| C7 | T7, T12 |
| C8 | T8, T9, T10, T13 |
| C9 | T9, T10, T14 |
| C10 | T11, T15 |
| C11 | T4, T8, T9, T10, T12, T13 |
