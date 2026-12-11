package br.com.radartricolor.persistence.readmodel;

import java.util.List;

/** Página de resultados; {@code page} começa em 0. */
public record Page<T>(List<T> items, int page, int size, long total) {}
