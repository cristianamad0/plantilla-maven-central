package io.github.tuusuario.milibreria;

import java.util.Objects;

/**
 * Ejemplo para que el proyecto compile y tenga una prueba. Bórralo y pon aquí tu código.
 *
 * <pre>{@code
 * Saludo.para("Ana"); // "¡Hola, Ana!"
 * }</pre>
 */
public final class Saludo {

  private Saludo() {}

  /**
   * Arma un saludo.
   *
   * @param nombre a quién saludar; no puede estar vacío
   * @return el saludo, por ejemplo "¡Hola, Ana!"
   * @throws IllegalArgumentException si el nombre está vacío
   */
  public static String para(String nombre) {
    Objects.requireNonNull(nombre, "nombre");
    if (nombre.isBlank()) {
      throw new IllegalArgumentException("El nombre no puede estar vacío");
    }
    return "¡Hola, " + nombre.trim() + "!";
  }
}
