# Cómo publicar en Maven Central

Esta guía lleva tu librería de cero a Maven Central, para que cualquiera la use con una dependencia en su `pom.xml`. La primera vez toma más o menos una hora; después, publicar una versión nueva es un comando.

GitHub Actions hace el trabajo pesado: compila, corre las pruebas, genera el Javadoc y los fuentes, firma todo con tu llave GPG y lo sube. Tú solo haces la configuración una vez y luego creas un *release*.

**Nunca guardes llaves, tokens ni frases de paso en el repositorio.** Van en los *secrets* de GitHub, que están cifrados y no se ven en los logs.

## 1. Lo que necesitas

- **JDK 17 o superior** (en Windows: `winget install --id EclipseAdoptium.Temurin.21.JDK`).
- **Git** y una cuenta de **GitHub**.
- **GitHub CLI** para crear releases y guardar secrets: `winget install --id GitHub.cli`.
- **GPG** para firmar: en Windows `winget install --id GnuPG.Gpg4win`; en macOS `brew install gnupg`; en Linux ya suele venir.
- Maven es opcional en tu computador: el CI de GitHub lo trae. Si quieres probar localmente, `mvn verify`.

Después de instalar algo con `winget`, abre una ventana nueva de PowerShell.

## 2. Crea tu repo e inicialízalo

1. En la página de la plantilla pulsa **Use this template → Create a new repository**. El nombre del repo será el `artifactId` (por ejemplo `fechas-utiles`).
2. Clónalo y entra a la carpeta:

   ```bash
   git clone https://github.com/tu-usuario/mi-libreria.git
   cd mi-libreria
   ```

3. Corre el inicializador. Te pregunta tu nombre, la descripción y el paquete de Java, con valores sugeridos:

   ```bash
   java Inicializar.java
   ```

   Pone tu usuario en el `groupId` (`io.github.` seguido de tu usuario en minúsculas), tu nombre en el `pom.xml` y en la licencia, mueve el código de ejemplo a tu paquete y se borra a sí mismo.

4. Sube el resultado:

   ```bash
   git add -A
   git commit -m "Inicializa la librería"
   git push
   ```

   En la pestaña **Actions** debe aparecer el CI en verde.

## 3. Tu cuenta en Maven Central

1. Entra a [central.sonatype.com](https://central.sonatype.com) con **Sign in → Continue with GitHub**.
2. En **View Namespaces** debe aparecer `io.github.tu-usuario` como **Verified**. Con GitHub se verifica solo; si no aparece, agrégalo y sigue las instrucciones de la página.
3. Ve a **View Account → Generate User Token**. Te muestra un **Username** y un **Password**: no son tu usuario de GitHub, son credenciales solo para publicar. Déjalos a mano; los vas a pegar en el paso siguiente.

## 4. Llave GPG y secrets

Maven Central exige que cada archivo vaya firmado y que tu llave pública esté en un servidor de llaves.

### En Windows, con el script

Desde la carpeta del repo:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\configurar-maven-central.ps1
```

El script:

1. Inicia sesión en GitHub si hace falta.
2. Te deja elegir una llave GPG que ya tengas o crea una nueva (te pide una frase de paso en una ventanita: anótala).
3. Publica tu llave pública en `keyserver.ubuntu.com`.
4. Comprueba la frase de paso exportando la llave (tres intentos).
5. Te pide el Username y el Password del token y los prueba contra Maven Central.
6. Guarda los 4 secrets en tu repo y verifica que quedaron.

Lo que escribes no se muestra en pantalla. Si tienes varias librerías, puedes guardar los secrets en todas a la vez:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\configurar-maven-central.ps1 -Repos libreria-uno,libreria-dos
```

### En macOS o Linux, a mano

```bash
gpg --quick-generate-key "Tu Nombre <tu-correo@ejemplo.com>" rsa4096 sign 3y
gpg --list-secret-keys --keyid-format=long        # copia el ID de la llave
gpg --keyserver hkps://keyserver.ubuntu.com --send-keys <ID>

gh secret set GPG_PRIVATE_KEY < <(gpg --armor --export-secret-keys <ID>)
gh secret set GPG_PASSPHRASE                        # pega la frase de paso
gh secret set MAVEN_CENTRAL_USERNAME                # pega el Username del token
gh secret set MAVEN_CENTRAL_PASSWORD                # pega el Password del token
gh secret list                                      # deben salir los 4
```

## 5. Publica una versión

1. Pon la versión en `pom.xml` (la plantilla trae `0.1.0`) y anota los cambios en `CHANGELOG.md`. Sube eso a `main` y espera el CI en verde.
2. Crea el release. Esto crea la etiqueta `v0.1.0` y dispara el workflow **Release**:

   ```bash
   gh release create v0.1.0 --generate-notes
   ```

3. Cuando el workflow termine en verde, entra a central.sonatype.com → **Deployments**. Tu versión aparece como **VALIDATED**. Revísala y pulsa **Publish**.
4. En unos minutos queda en Maven Central. La búsqueda de central.sonatype.com y el badge del README pueden tardar hasta un par de horas en mostrarla.

Si el workflow **Release** no arranca al crear el release (a veces GitHub no lo dispara), ve a **Actions → Release → Run workflow**, elige la etiqueta en *Use workflow from* y dale **Run workflow**.

Si prefieres que se publique sin el paso manual, cambia `central.autoPublish` a `true` en `pom.xml`.

**Una versión publicada no se puede borrar ni reemplazar.** Si algo sale mal, corrige y publica la siguiente (`0.1.1`).

## 6. Después de publicar

- **Dependabot** abre un pull request al mes con las actualizaciones de Maven y de GitHub Actions, agrupadas. Si el CI está en verde, fusiónalo.
- Para la versión siguiente: cambia la versión en `pom.xml`, actualiza `CHANGELOG.md` y repite el paso 5.
- Agrega *topics* al repo (por ejemplo `java`, `maven-central` y el tema de tu librería) en el engranaje de **About**: ayudan a que te encuentren.

## Problemas comunes

| Síntoma | Causa y solución |
|---|---|
| `401` o `403` al subir | El token de Sonatype está mal o se regeneró. Genera uno nuevo y vuelve a guardar `MAVEN_CENTRAL_USERNAME` y `MAVEN_CENTRAL_PASSWORD`. |
| `gpg: signing failed: Bad passphrase` | `GPG_PASSPHRASE` no corresponde a `GPG_PRIVATE_KEY`. Vuelve a correr el script con la misma llave. |
| `Invalid signature` o `Could not find a public key` en Deployments | La llave pública no llegó al servidor. `gpg --keyserver hkps://keyserver.ubuntu.com --send-keys <ID>` y espera unos minutos. |
| `Namespace ... is not verified` | El `groupId` del `pom.xml` no coincide con tu namespace verificado. Debe ser `io.github.<tu usuario en minúsculas>`. |
| El workflow dice que la etiqueta no coincide | La etiqueta `vX.Y.Z` debe ser igual a la versión del `pom.xml`. Borra el release y la etiqueta, corrige y créalo de nuevo. |
| Falla el Javadoc | Todo lo público necesita comentario Javadoc con `@param`, `@return` y `@throws`. El CI corre el mismo chequeo que el release. |
| `Component ... already exists` | Esa versión ya se publicó. Sube la versión en el `pom.xml`. |

## Qué hace cada archivo

| Archivo | Para qué |
|---|---|
| `pom.xml` | Datos que exige Maven Central (nombre, descripción, URL, licencia, autor, SCM) y el perfil `release` que firma y sube. |
| `.github/workflows/ci.yml` | Compila, prueba y genera el Javadoc con Java 17 y 21 en cada push y pull request. |
| `.github/workflows/release.yml` | Publica cuando creas una etiqueta `v*`; revisa que coincida con el `pom.xml`. |
| `.github/dependabot.yml` | Actualizaciones mensuales agrupadas. |
| `scripts/configurar-maven-central.ps1` | Configura la llave GPG y los 4 secrets en Windows. |
