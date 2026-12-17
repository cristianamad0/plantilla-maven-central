# plantilla-maven-central

[![Plantilla](https://github.com/cristianamad0/plantilla-maven-central/actions/workflows/plantilla.yml/badge.svg)](https://github.com/cristianamad0/plantilla-maven-central/actions/workflows/plantilla.yml)

Plantilla para crear una **librería de Java y publicarla en Maven Central** con GitHub Actions, con la guía completa **en español** y un script que configura la llave GPG y los secrets desde **Windows**.

Es la misma estructura con la que se publicaron [festivos-colombia](https://github.com/cristianamad0/festivos-colombia), [prestaciones-colombia](https://github.com/cristianamad0/prestaciones-colombia), [cufe-colombia](https://github.com/cristianamad0/cufe-colombia) y otras librerías.

## Qué trae

- `pom.xml` con todo lo que exige Maven Central: licencia, autor, SCM, fuentes, Javadoc, firma GPG y el plugin oficial de publicación de Sonatype. Java 17, JUnit 6, sin dependencias.
- **CI** con Java 17 y 21 que corre las pruebas y el mismo chequeo de Javadoc que el release, para que no falle al publicar.
- **Release** al crear una etiqueta `vX.Y.Z`: revisa que coincida con el `pom.xml`, firma y sube. Tú confirmas con un clic en central.sonatype.com.
- **Dependabot** con un solo pull request al mes por ecosistema.
- **CodeQL** en cada pull request y cada semana, acciones fijadas por SHA y un `SECURITY.md` para que te reporten vulnerabilidades en privado.
- `Inicializar.java`: pone tu usuario, librería, paquete y nombre en todos los archivos con un comando, sin instalar nada aparte del JDK.
- `scripts/configurar-maven-central.ps1`: crea o reutiliza tu llave GPG, la publica, prueba tu token de Sonatype y guarda los 4 secrets sin mostrarlos en pantalla.
- [PUBLICAR.md](PUBLICAR.md): la guía paso a paso, con los errores más comunes y cómo resolverlos.

## Empezar

1. **Use this template → Create a new repository.** El nombre del repo será el `artifactId`.
2. Clónalo y, dentro de la carpeta:

   ```bash
   java Inicializar.java
   ```

3. Sube los cambios y sigue [PUBLICAR.md](PUBLICAR.md) desde el paso 3.

```bash
git add -A && git commit -m "Inicializa la librería" && git push
```

## Licencia

La plantilla está bajo [MIT No Attribution](LICENSE): úsala como quieras, sin tener que dar crédito. El inicializador le pone a tu librería una licencia MIT a tu nombre; cámbiala si prefieres otra.

---

## English

A GitHub template to create a Java 17 library and publish it to Maven Central with GitHub Actions: complete `pom.xml`, CI on Java 17 and 21, tag-triggered release with GPG signing and the Sonatype Central plugin, grouped Dependabot updates, a one-command initializer (`java Inicializar.java`) and a PowerShell script that sets up the GPG key and the four repository secrets on Windows. The step-by-step guide is in Spanish ([PUBLICAR.md](PUBLICAR.md)).
