# Brief 002: nativo

## Objetivo

Esqueleto caminante: publicar `gchaldu` como binario nativo compilado con GraalVM y que se instale con `brew install gchaldu/tap/gchaldu`. El binario se arma para macOS, Linux y Windows, se publica en GitHub Releases con JReleaser, y Homebrew lo distribuye en macOS y Linux.

## Por qué ahora

Todavía no hace nada útil, y es justo el momento: con poco código, cualquier problema de Native Image, del CI o de la publicación aparece aislado y es fácil de encontrar. Desde acá, cada iteración termina en un binario que se puede instalar.

Antes de publicar se corrigen dos cosas de la iteración 1 que se ven apenas alguien instala la CLI: `gchaldu` sin argumentos y la falta de una descripción en la ayuda.

## Qué incluye

### Ajustes a la CLI (primero, antes del binario)

- `gchaldu` sin argumentos muestra la ayuda en castellano y sale con código 0. Hoy muestra un stack trace en inglés y sale con 1. Solución esperada: `GchalduCommand` implementa `Callable<Integer>`, recibe el `CommandSpec` con `@Spec`, y `call()` muestra el uso con `spec.commandLine().usage(spec.commandLine().getOut())` y devuelve `ExitCode.OK`.
- La ayuda dice qué hace `gchaldu`: `description` y `descriptionHeading` en `@Command`, en castellano. Texto sugerido: "Configura agentes de código (Claude Code y OpenCode 2) para trabajar en proyectos Java/Spring."

### Binario nativo

- Compilación con GraalVM Native Image para JDK 25, con el plugin de Maven de GraalVM, dentro de un perfil de Maven (por ejemplo, `native`). Así `./mvnw verify` sigue funcionando con Temurin, sin GraalVM.
- La configuración que necesita Native Image para Picocli se genera con el procesador de anotaciones de Picocli (`picocli-codegen`), no a mano. Es la reflexión de Picocli que permite la constitución.
- El recurso `app.properties` tiene que viajar dentro del binario: `--version` del binario nativo muestra la versión del `pom.xml`.
- Plataformas: macOS arm64 (`macos-latest`), Linux x64 (`ubuntu-latest`) y Windows x64 (`windows-latest`).

### CI y publicación

- El workflow de CI actual corre `push` solo en `main`. Hoy corre dos veces por commit en los pull requests (`push` y `pull_request`).
- El binario nativo se construye en GitHub Actions en los tres sistemas, y cada uno se ejecuta al menos con `--version` como prueba de humo.
- Release al pushear un tag `v<versión>` (el primero, `v0.1.0`): se construyen los tres binarios y JReleaser crea el GitHub Release con los tres y actualiza la fórmula de Homebrew en el repo `gchaldu/homebrew-tap`.
- La primera versión publicada es `0.1.0`.

### Arnés del repo

- `AGENTS.md`: agregar la regla de vocabulario. Para decir que algo no cumple una regla, la spec o la constitución, se usa "no cumple", "va en contra de" o "no respeta". La regla se redacta sin nombrar las palabras que reemplaza.
- `opencode.json`: permitir ejecutar el binario nativo local (por ejemplo, `./target/gchaldu *`), igual que hoy se permite `java -jar target/*`.
- `AGENTS.md`: sumar el comando para probar el binario nativo, al lado de los que ya están.

## Preparación (la hace Gabriel, no el agente)

Hecho:

- GraalVM Community para JDK 25 instalada con SDKMAN (`25.6.5.1-graalce`), sin ser el Java por defecto. El default sigue siendo Temurin 25.
- `gh` instalado y con sesión iniciada.

Pendiente, cuando el plan llegue a la publicación:

- Crear el repo público `gchaldu/homebrew-tap`.
- Crear un token de GitHub con permiso de escritura sobre ese repo y guardarlo como secret del repo `gchaldu-cli`. El `GITHUB_TOKEN` del workflow solo puede escribir en su propio repo, así que no alcanza para actualizar el tap.

## Qué queda afuera

- Scoop (iteración 9, junto con el resto de Windows).
- macOS Intel y Linux arm64.
- Firma y notarización en macOS. Instalado con Homebrew funciona sin firmar; quien baje el binario a mano desde el navegador va a ver el aviso de Gatekeeper. Se acepta en esta iteración.
- Correr los tests JUnit dentro del binario nativo. Alcanza con la prueba de humo del binario real.
- Los subcomandos `init`, `install`, `sync` y `doctor`, el manejador de errores completo y un ayudante para los tests (iteración 3).
- `jlink` como plan B. Si Native Image no funciona, se frena y se documenta el bloqueo, como dice la constitución.

## Criterios de aceptación sugeridos

La spec puede ajustarlos, pero tiene que cubrir al menos estos. Cuando un criterio habla de "una sola vez", se refiere al código y la configuración del build, no a la documentación.

- C1: `gchaldu` sin argumentos muestra la ayuda en castellano y sale con código 0.
- C2: la ayuda incluye la descripción de qué hace `gchaldu`.
- C3: los comportamientos de la iteración 1 se mantienen: `--version`, `--help` y opción desconocida con código 2.
- C4: en la Mac, el build nativo genera un binario que cumple C1, C2 y C3, y su `--version` muestra la versión del `pom.xml`.
- C5: `./mvnw verify` funciona con Temurin, sin GraalVM, y termina sin warnings.
- C6: en un pull request, el workflow de CI corre una sola vez por commit.
- C7: GitHub Actions construye el binario nativo en macOS, Linux y Windows, y cada uno responde a `--version` con código 0.
- C8: al pushear el tag `v0.1.0` se crea un GitHub Release con los tres binarios.
- C9: la fórmula de `gchaldu` queda publicada en `gchaldu/homebrew-tap`.
- C10: en la Mac de Gabriel, `brew install gchaldu/tap/gchaldu` instala el binario y `gchaldu --version` muestra `gchaldu 0.1.0` con código 0.
- C11: la versión aparece una sola vez en el código y la configuración del build, en `pom.xml`. El tag de git tiene que coincidir con ella.

## Preguntas para la spec

Cada una con una opción propuesta. La spec las responde o las pregunta.

- Cómo encuentra Maven a GraalVM en la Mac sin cambiar el Java por defecto. Propuesta: la variable `GRAALVM_HOME` apuntando a la GraalVM de SDKMAN, si el plugin de GraalVM la usa (verificarlo con Context7).
- Si `picocli-codegen`, el plugin de Maven de GraalVM y la forma de correr JReleaser (plugin de Maven, CLI o action) necesitan un ADR según la regla de dependencias de la constitución. Propuesta: un ADR para la estrategia de publicación, y `picocli-codegen` como parte de Picocli.
- Cómo se nombran los archivos del release. Propuesta: el formato por defecto de JReleaser, con sistema y arquitectura en el nombre.
- Cómo se pasa de `0.1.0-SNAPSHOT` a `0.1.0` para el release y de vuelta a la siguiente `SNAPSHOT`. Propuesta: a mano en `pom.xml`, en commits propios, hasta que haya más releases.

Las versiones de GraalVM, de los plugins, de JReleaser y de las actions se consultan en Context7 o DeepWiki, no se suponen.
