Estado: aprobado

# Spec 002: nativo

## Objetivo

Publicar `gchaldu` `0.1.0` como binario nativo de GraalVM para macOS arm64, Linux x64 y Windows x64, distribuido mediante GitHub Releases y Homebrew. Antes del build nativo, corregir la ejecución sin argumentos y completar la descripción de la ayuda.

## Alcance

### Entra

- `gchaldu` sin argumentos muestra la ayuda en castellano y sale con código `0`; la ayuda describe el propósito de la CLI.
- Conservar los comportamientos de `--version`, `--help` y opción desconocida del jar de la iteración 1.
- Perfil Maven `native` con GraalVM Native Build Tools, configuración de Picocli generada por `picocli-codegen` y recurso `app.properties` incluido en el binario.
- Binario local `target/gchaldu` (`target/gchaldu.exe` en Windows), sin cambiar Temurin como JDK por defecto para `./mvnw verify`.
- CI con una sola ejecución por commit de pull request, verificación con Temurin y build nativo con prueba de humo en `macos-latest`, `ubuntu-latest` y `windows-latest`.
- Workflow de release disparado por tags `v<versión>`, con validación de que el tag coincide con la versión del `pom.xml`, build de los tres binarios y publicación mediante JReleaser.
- GitHub Release `v0.1.0` con los tres binarios y fórmula multiplataforma para macOS y Linux en `gchaldu/homebrew-tap`.
- Actualización de `README.md` con la instalación mediante Homebrew.
- Arnés del repositorio: regla de vocabulario y comando nativo en `AGENTS.md`, y permiso para ejecutar el binario local en `opencode.json`.
- ADR de la estrategia de publicación nativa y Homebrew.

### Queda afuera

- Scoop, macOS Intel y Linux arm64.
- Firma y notarización en macOS; se acepta el aviso de Gatekeeper al descargar el binario manualmente.
- Ejecutar los tests JUnit dentro del binario nativo; la verificación nativa es una prueba de humo del ejecutable real.
- Los subcomandos `init`, `install`, `sync` y `doctor`, el manejador de errores completo y el ayudante para tests de la iteración 3.
- `jlink` como alternativa: un bloqueo de Native Image se documenta y se frena.
- Automatizar el cambio de versión del `pom.xml` o la creación de tags.

## Criterios de aceptación

- **C1**: Un test de aceptación ejecuta `GchalduCommand.newCommandLine().execute()` sin argumentos y verifica ayuda en castellano y código `0`. Además, `java -jar target/gchaldu.jar` produce el mismo resultado sin stack trace.
- **C2**: Un test de aceptación verifica que la ayuda contiene `Descripción:` y `Configura agentes de código (Claude Code y OpenCode 2) para trabajar en proyectos Java/Spring.`; `java -jar target/gchaldu.jar --help` lo confirma sobre el jar real.
- **C3**: Los tests de aceptación existentes y sus ejecuciones sobre el jar confirman que `--version` muestra la versión del `pom.xml` y sale con `0`, `--help` sale con `0`, y `--opcion-desconocida` muestra `Opción desconocida '--opcion-desconocida'` y sale con `2`.
- **C4**: En la Mac de Gabriel, `GRAALVM_HOME="$HOME/.sdkman/candidates/java/25.6.5.1-graalce" ./mvnw -Pnative package` genera `target/gchaldu`. Ejecutar ese binario sin argumentos y con `--help`, `--version` y `--opcion-desconocida` cumple C1, C2 y C3; en particular, `--version` muestra la versión del `pom.xml`, demostrando que `app.properties` está embebido.
- **C5**: Con Temurin 25 como JDK y sin `GRAALVM_HOME`, `./mvnw verify` termina con `BUILD SUCCESS` y sin líneas `[WARNING]` ni `[ERROR]` en la salida de Maven; el log no muestra ejecución de Native Image. El criterio mide el build del proyecto, no los avisos que la JVM imprime sobre el propio Maven.
- **C6**: Después de actualizar un pull request, `gh run list --commit <sha> --workflow ci.yml --json databaseId` devuelve una sola ejecución de CI para ese commit.
- **C7**: La ejecución de CI contiene y completa con éxito un build nativo en cada uno de `macos-latest`, `ubuntu-latest` y `windows-latest`; el log de cada job muestra la ejecución de `target/gchaldu --version` (o `target/gchaldu.exe --version`) y su código `0`. Se comprueba con `gh run view <run-id> --log`.
- **C8**: La última tarea de la rama `002-nativo` deja el `pom.xml` en `0.1.0`. Después de mergear su PR a `main`, Gabriel crea el tag sobre el merge commit con `git tag v0.1.0 <merge-commit-de-main>` y lo sube con `git push origin v0.1.0`; al finalizar el workflow disparado desde ese commit de `main`, `gh release view v0.1.0 --json tagName,assets` muestra ese tag y tres assets: macOS arm64, Linux x64 y Windows x64.
- **C9**: Después del release, `gh api repos/gchaldu/homebrew-tap/contents/Formula/gchaldu.rb` responde con éxito y la fórmula declara la versión `0.1.0` y los artefactos de macOS arm64 y Linux x64 con sus checksums.
- **C10**: En la Mac de Gabriel, `brew install gchaldu/tap/gchaldu` instala la CLI y `gchaldu --version` muestra exactamente `gchaldu 0.1.0` y sale con código `0`.
- **C11**: La versión literal del proyecto aparece una sola vez en el código y la configuración del build, en `<version>` del `pom.xml`; `app.properties` y los nombres de artefactos usan la versión interpolada, sin copias literales. Esta unicidad se verifica antes del merge del PR. Después del merge, el workflow obtiene la versión con `./mvnw help:evaluate -Dexpression=project.version -q -DforceStdout` y falla antes de publicar si no coincide con el tag sin la `v` inicial.

## Decisiones

1. **La raíz implementa `Callable<Integer>`**. `GchalduCommand` recibe `CommandSpec` con `@Spec`; `call()` escribe el uso con el `PrintWriter` configurado y devuelve `ExitCode.OK`. Así la ejecución sin argumentos usa el mismo mecanismo de ayuda y captura de salida que los tests, sin imprimir un stack trace.
2. **Descripción explícita en `@Command`**. Se configuran `descriptionHeading = "Descripción:%n"` y la descripción sugerida por el brief, en castellano y sin duplicarla en otros archivos de código.
3. **Build nativo opt-in con el perfil `native`**. `native-maven-plugin` `1.1.20` ejecuta `compile-no-fork` durante `package`, con `imageName` `gchaldu` y fallback deshabilitado. El `verify` normal no necesita GraalVM ni compila tests nativos. La versión del plugin fue verificada en Context7 y Maven Central.
4. **GraalVM local seleccionado con `GRAALVM_HOME`**. Native Build Tools busca `native-image` en `GRAALVM_HOME`, luego `JAVA_HOME` y `PATH`; por eso la variable se define solo en el comando del perfil nativo y Maven puede seguir ejecutándose con Temurin. En CI se usa `graalvm/setup-graalvm` con GraalVM Community para JDK 25.
5. **Configuración de Picocli generada, no escrita a mano**. Desde JDK 23, `javac` no ejecuta procesadores de anotaciones solo por estar en el classpath: el procesamiento debe configurarse explícitamente. Por eso `picocli-codegen` `4.7.7`, alineado con la dependencia Picocli, se declara en `annotationProcessorPaths` de `maven-compiler-plugin` y recibe `-Aproject=${project.groupId}/${project.artifactId}`; la configuración generada viaja en el jar. Para incluir `app.properties`, se agrega `src/main/resources/META-INF/native-image/io.github.gchaldu/gchaldu/reachability-metadata.json` con `{ "resources": [ { "glob": "app.properties" } ] }`. Native Image lo descubre automáticamente desde el classpath; este es el formato de metadata verificado con Context7 para GraalVM `25.6.5.1` y no requiere opciones experimentales `-H:` de `native-image`, que generarían warnings.
6. **CI separa triggers, no responsabilidades**. `ci.yml` corre en `pull_request` y en `push` únicamente sobre `main`. Los jobs de verificación y nativo pertenecen al mismo workflow para que C6 siga siendo una única ejecución por commit de pull request.
7. **Release en dos etapas dentro de un workflow por tags, ensayado en PRs acotados**. Además de dispararse por tags `v<versión>`, el workflow corre en `pull_request` únicamente cuando cambian `.github/workflows/release.yml` o `jreleaser.yml`. En ambos modos, los tres runners compilan y suben su binario como artifact; un job final en Ubuntu los reúne y ejecuta JReleaser una sola vez. En el PR no se valida ningún tag y se usa `full-release --dry-run`, sin publicar ni modificar repositorios remotos; con un tag se valida la versión y se publica. Esto permite comprobar los tres builds y la configuración de JReleaser antes del merge, evita tres releases concurrentes y respeta la imposibilidad de cross-compilar Native Image.
8. **JReleaser mediante su GitHub Action**. Se usa `jreleaser/release-action@v2` con JReleaser `1.27.0` y `full-release`, en lugar del plugin Maven: la publicación ocurre una sola vez después de reunir artefactos producidos por tres builds Maven independientes. El checkout del release usa `fetch-depth: 0`. Las versiones fueron verificadas en la documentación oficial y Maven Central.
9. **Distribución `FLAT_BINARY` y fórmula multiplataforma**. JReleaser publica los ejecutables individuales y genera una fórmula con `multiPlatform` habilitado para macOS y Linux. Los assets siguen el formato con versión, sistema y arquitectura: `gchaldu-0.1.0-osx-aarch_64`, `gchaldu-0.1.0-linux-x86_64` y `gchaldu-0.1.0-windows-x86_64.exe`; el valor de versión se interpola, no se repite en la configuración.
10. **Tokens con responsabilidades separadas**. `JRELEASER_GITHUB_TOKEN` usa el `GITHUB_TOKEN` del repositorio para el release; `JRELEASER_HOMEBREW_GITHUB_TOKEN` usa un secret con un fine-grained PAT limitado a `gchaldu/homebrew-tap` y permiso `Contents: read and write`. Gabriel crea el tap y guarda ese secret antes de publicar.
11. **Una sola fuente de versión y release desde `main`**. La última tarea de la rama `002-nativo` cambia el `pom.xml` de `0.1.0-SNAPSHOT` a `0.1.0`. C1 a C7 y la unicidad de versión de C11 se verifican en la rama y su PR, antes del merge; C8, C9, C10 y la validación del tag de C11 se verifican después del merge. Una vez mergeado el PR, Gabriel crea `v0.1.0` sobre el merge commit de `main` y lo sube: el release no sale de la rama. El cambio a `0.2.0-SNAPSHOT` se hace en el primer commit de la rama de la iteración 3, porque agrega funcionalidad, y nunca en un commit directo sobre `main`. El workflow pasa la versión evaluada del POM a `JRELEASER_PROJECT_VERSION` y valida el tag antes de construir o publicar.
12. **La estrategia de publicación merece un ADR**. Se agrega `docs/adr/0004-publicacion-nativa-y-homebrew.md` para dejar constancia del flujo por tags, los artifacts entre jobs, los nombres de binarios, el tap y los dos tokens. No se agregan ADR de dependencias para Native Build Tools o JReleaser porque ya están en el stack de la constitución, ni para `picocli-codegen` porque es el módulo oficial de build de Picocli y usa la misma versión.
13. **El arnés acompaña al ejecutable**. `AGENTS.md` documenta el build y la prueba de `target/gchaldu`, además de la regla de vocabulario pedida; `opencode.json` permite `./target/gchaldu *`. `README.md` reemplaza el aviso de que no hay versión instalable por el comando de Homebrew verificado en C10.

## Preguntas

Ninguna pendiente. Las cuatro cuestiones del brief quedan resueltas en las decisiones 4, 8, 9, 11 y 12; la preparación externa del tap y su token queda a cargo de Gabriel, como estaba definido.
