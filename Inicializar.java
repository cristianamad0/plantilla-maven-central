import java.io.BufferedReader;
import java.io.Console;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Year;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Convierte la plantilla en tu librer\u00eda: pone tu usuario, el nombre de la librer\u00eda, el paquete de
 * Java, tu nombre y la descripci\u00f3n en todos los archivos, mueve el c\u00f3digo al paquete nuevo y se
 * borra a s\u00ed mismo.
 *
 * <p>Uso, desde la carpeta del repo (Java 17 o superior, sin compilar nada antes):
 *
 * <pre>
 *   java Inicializar.java
 *   java Inicializar.java --usuario ana-dev --libreria fechas-utiles --nombre "Ana P\u00e9rez"
 *       --descripcion "Utilidades de fechas" --paquete io.github.anadev.fechas
 * </pre>
 *
 * Lo que no pases como argumento te lo pregunta, con un valor sugerido sacado de git.
 */
public class Inicializar {

  private static final String PAQUETE = "io.github.tuusuario.milibreria";
  private static final String GRUPO = "io.github.tu-usuario";
  private static final String USUARIO = "tu-usuario";
  private static final String LIBRERIA = "mi-libreria";
  private static final String NOMBRE = "Tu Nombre";
  private static final String DESCRIPCION = "Descripci\u00f3n corta de lo que hace tu librer\u00eda.";
  private static final String ANIO = "2026";

  private static final Set<String> TEXTO =
      Set.of(".java", ".xml", ".md", ".yml", ".yaml", ".txt", ".ps1", ".properties", ".gitignore");
  private static final Set<String> PALABRAS_RESERVADAS =
      Set.of("abstract", "assert", "boolean", "break", "byte", "case", "catch", "char", "class",
          "const", "continue", "default", "do", "double", "else", "enum", "extends", "final",
          "finally", "float", "for", "goto", "if", "implements", "import", "instanceof", "int",
          "interface", "long", "native", "new", "package", "private", "protected", "public",
          "return", "short", "static", "strictfp", "super", "switch", "synchronized", "this",
          "throw", "throws", "transient", "try", "void", "volatile", "while", "true", "false",
          "null", "var", "record", "yield", "sealed", "permits");

  private final Path raiz = Path.of("").toAbsolutePath();
  private final Console consola = System.console();
  private final BufferedReader entrada =
      new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));

  public static void main(String[] args) throws IOException {
    try {
      new Inicializar().ejecutar(leerArgumentos(args));
    } catch (IllegalArgumentException | IllegalStateException e) {
      System.err.println();
      System.err.println("No se hizo ning\u00fan cambio: " + e.getMessage());
      System.exit(1);
    }
  }

  private void ejecutar(Map<String, String> args) throws IOException {
    Path pom = raiz.resolve("pom.xml");
    if (!Files.exists(pom)) {
      throw new IllegalStateException("corre esto desde la carpeta del repo, donde est\u00e1 pom.xml.");
    }
    if (!Files.readString(pom, StandardCharsets.UTF_8).contains(GRUPO)) {
      throw new IllegalStateException("este repo ya est\u00e1 inicializado.");
    }

    String[] remoto = remotoDeGit();
    if (remoto != null
        && remoto[0].equalsIgnoreCase("cristianamad0")
        && remoto[1].equalsIgnoreCase("plantilla-maven-central")
        && !args.containsKey("forzar")) {
      throw new IllegalStateException(
          "esta es la plantilla original. Crea tu repo con \"Use this template\" y corre esto all\u00e1.");
    }

    System.out.println("Vamos a convertir la plantilla en tu librer\u00eda.");
    System.out.println("Enter acepta el valor entre corchetes.");
    System.out.println();

    String usuario = pedir(args, "usuario", "Tu usuario de GitHub", remoto == null ? null : remoto[0]);
    if (!usuario.matches("[A-Za-z0-9](?:[A-Za-z0-9-]{0,38})")) {
      throw new IllegalArgumentException("\"" + usuario + "\" no parece un usuario de GitHub.");
    }
    String libreria =
        pedir(args, "libreria", "Nombre de la librer\u00eda (artifactId)", remoto == null ? null : remoto[1])
            .toLowerCase(Locale.ROOT);
    if (!libreria.matches("[a-z0-9][a-z0-9._-]*")) {
      throw new IllegalArgumentException(
          "el nombre de la librer\u00eda solo puede tener min\u00fasculas, n\u00fameros, puntos, guiones y guiones bajos.");
    }
    String nombre = pedir(args, "nombre", "Tu nombre (autor)", git("config", "user.name"));
    String descripcion = pedir(args, "descripcion", "Una frase de qu\u00e9 hace", null);
    String paquete =
        pedir(args, "paquete", "Paquete de Java",
            "io.github." + segmento(usuario) + "." + segmento(libreria));
    if (!paquete.matches("[a-z_][a-z0-9_]*(\\.[a-z_][a-z0-9_]*)+")
        || Stream.of(paquete.split("\\.")).anyMatch(PALABRAS_RESERVADAS::contains)) {
      throw new IllegalArgumentException("\"" + paquete + "\" no es un paquete de Java v\u00e1lido.");
    }
    String grupo = "io.github." + usuario.toLowerCase(Locale.ROOT);
    String anio = String.valueOf(Year.now().getValue());

    System.out.println();
    System.out.println("  groupId     " + grupo);
    System.out.println("  artifactId  " + libreria);
    System.out.println("  paquete     " + paquete);
    System.out.println("  autor       " + nombre);
    System.out.println();
    if (!args.containsKey("si")) {
      String ok = leerLinea("\u00bfAplico estos cambios? [S/n] ");
      if (ok != null && ok.trim().toLowerCase(Locale.ROOT).startsWith("n")) {
        throw new IllegalStateException("cancelado.");
      }
    }

    Map<String, String> cambios = new LinkedHashMap<>();
    cambios.put(PAQUETE, paquete);
    cambios.put(GRUPO, grupo);
    cambios.put(USUARIO + "/" + LIBRERIA, usuario + "/" + libreria);
    cambios.put(LIBRERIA, libreria);
    cambios.put(USUARIO, usuario);
    cambios.put(NOMBRE, nombre);
    cambios.put(DESCRIPCION, descripcion);
    cambios.put("<inceptionYear>" + ANIO + "</inceptionYear>", "<inceptionYear>" + anio + "</inceptionYear>");
    cambios.put("Copyright (c) " + ANIO + " ", "Copyright (c) " + anio + " ");

    int archivos = 0;
    for (Path archivo : archivosDeTexto()) {
      String antes = Files.readString(archivo, StandardCharsets.UTF_8);
      String despues = antes;
      for (Map.Entry<String, String> cambio : cambios.entrySet()) {
        despues = despues.replace(cambio.getKey(), cambio.getValue());
      }
      if (!despues.equals(antes)) {
        Files.writeString(archivo, despues, StandardCharsets.UTF_8);
        archivos++;
      }
    }

    moverPaquete("src/main/java", paquete);
    moverPaquete("src/test/java", paquete);

    Path plantilla = raiz.resolve(".plantilla");
    Files.move(plantilla.resolve("README.md"), raiz.resolve("README.md"), StandardCopyOption.REPLACE_EXISTING);
    Files.move(plantilla.resolve("LICENSE"), raiz.resolve("LICENSE"), StandardCopyOption.REPLACE_EXISTING);
    borrar(plantilla);
    Files.deleteIfExists(raiz.resolve(".github/workflows/plantilla.yml"));
    Files.deleteIfExists(raiz.resolve("Inicializar.java"));

    System.out.println();
    System.out.println("Listo: " + archivos + " archivos actualizados y el c\u00f3digo movido a " + paquete + ".");
    System.out.println();
    System.out.println("Sigue con PUBLICAR.md. En resumen:");
    System.out.println("  1. git add -A && git commit -m \"Inicializa la librer\u00eda\" && git push");
    System.out.println("  2. Entra con GitHub a https://central.sonatype.com (namespace " + grupo + ").");
    System.out.println("  3. Guarda los secrets: scripts\\configurar-maven-central.ps1 (Windows) o los pasos de PUBLICAR.md.");
    System.out.println("  4. gh release create v0.1.0 --generate-notes  y luego Publish en central.sonatype.com.");
  }

  /** The owner and repository of the "origin" remote on GitHub, or null. */
  private String[] remotoDeGit() {
    String url = git("remote", "get-url", "origin");
    if (url == null) {
      return null;
    }
    Matcher m = Pattern.compile("github\\.com[:/]([^/]+)/([^/]+?)(?:\\.git)?/?$").matcher(url.trim());
    return m.find() ? new String[] {m.group(1), m.group(2)} : null;
  }

  private static String git(String... args) {
    List<String> comando = new ArrayList<>();
    comando.add("git");
    comando.addAll(List.of(args));
    try {
      Process p = new ProcessBuilder(comando).redirectErrorStream(true).start();
      String salida = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
      return p.waitFor() == 0 && !salida.isEmpty() ? salida : null;
    } catch (IOException e) {
      return null;
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      return null;
    }
  }

  private String pedir(Map<String, String> args, String clave, String pregunta, String sugerido)
      throws IOException {
    String valor = args.get(clave);
    if (valor == null) {
      String linea = leerLinea(pregunta + (sugerido == null ? "" : " [" + sugerido + "]") + ": ");
      valor = linea == null || linea.isBlank() ? sugerido : linea;
    }
    if (valor == null || valor.isBlank()) {
      throw new IllegalArgumentException("falta " + clave + " (p\u00e1salo con --" + clave + ").");
    }
    return valor.trim();
  }

  private String leerLinea(String pregunta) throws IOException {
    if (consola != null) {
      return consola.readLine("%s", pregunta);
    }
    System.out.print(pregunta);
    System.out.flush();
    return entrada.readLine();
  }

  /** A valid Java package segment from a name: "Festivos-Colombia" becomes "festivoscolombia". */
  static String segmento(String nombre) {
    String s = nombre.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "");
    if (s.isEmpty()) {
      s = "lib";
    }
    if (Character.isDigit(s.charAt(0))) {
      s = "_" + s;
    }
    return PALABRAS_RESERVADAS.contains(s) ? s + "_" : s;
  }

  private List<Path> archivosDeTexto() throws IOException {
    try (Stream<Path> todos = Files.walk(raiz)) {
      return todos
          .filter(Files::isRegularFile)
          .filter(p -> !raiz.relativize(p).startsWith(".git"))
          .filter(p -> !raiz.relativize(p).startsWith("target"))
          .filter(p -> !p.getFileName().toString().equals("Inicializar.java"))
          .filter(p -> {
            String n = p.getFileName().toString();
            int punto = n.lastIndexOf('.');
            return n.equals("LICENSE") || (punto >= 0 && TEXTO.contains(n.substring(punto)));
          })
          .toList();
    }
  }

  private void moverPaquete(String fuentes, String paquete) throws IOException {
    Path viejo = raiz.resolve(fuentes).resolve(PAQUETE.replace('.', '/'));
    Path nuevo = raiz.resolve(fuentes).resolve(paquete.replace('.', '/'));
    if (!Files.isDirectory(viejo) || viejo.equals(nuevo)) {
      return;
    }
    Files.createDirectories(nuevo);
    try (Stream<Path> archivos = Files.list(viejo)) {
      for (Path archivo : archivos.toList()) {
        Files.move(archivo, nuevo.resolve(archivo.getFileName()));
      }
    }
    // Borra las carpetas que quedaron vac\u00edas, de la m\u00e1s profunda hacia arriba.
    Path carpeta = viejo;
    Path base = raiz.resolve(fuentes);
    while (!carpeta.equals(base) && !nuevo.startsWith(carpeta)) {
      try (Stream<Path> dentro = Files.list(carpeta)) {
        if (dentro.findAny().isPresent()) {
          break;
        }
      }
      Files.delete(carpeta);
      carpeta = carpeta.getParent();
    }
  }

  private static void borrar(Path carpeta) throws IOException {
    if (!Files.exists(carpeta)) {
      return;
    }
    try (Stream<Path> todo = Files.walk(carpeta)) {
      for (Path p : todo.sorted(Comparator.reverseOrder()).toList()) {
        Files.delete(p);
      }
    }
  }

  private static Map<String, String> leerArgumentos(String[] args) {
    Map<String, String> valores = new HashMap<>();
    for (int i = 0; i < args.length; i++) {
      String arg = args[i];
      if (!arg.startsWith("--")) {
        throw new IllegalArgumentException("no entiendo \"" + arg + "\". Usa --clave valor.");
      }
      String clave = arg.substring(2);
      String valor = null;
      int igual = clave.indexOf('=');
      if (igual >= 0) {
        valor = clave.substring(igual + 1);
        clave = clave.substring(0, igual);
      } else if (!clave.equals("si") && !clave.equals("forzar")) {
        if (i + 1 >= args.length) {
          throw new IllegalArgumentException("falta el valor de --" + clave + ".");
        }
        valor = args[++i];
      }
      if (!Set.of("usuario", "libreria", "nombre", "descripcion", "paquete", "si", "forzar").contains(clave)) {
        throw new IllegalArgumentException("no conozco --" + clave + ".");
      }
      valores.put(clave, valor == null ? "" : valor);
    }
    return valores;
  }
}
