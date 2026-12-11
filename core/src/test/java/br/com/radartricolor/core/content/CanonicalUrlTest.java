package br.com.radartricolor.core.content;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class CanonicalUrlTest {

  @Test
  void removeRastreamentoFragmentoBarraFinalEWww() {
    var url =
        CanonicalUrl.of(
            "HTTP://WWW.ge.globo.com/sp/futebol/times/sao-paulo/noticia/x.ghtml/?utm_source=tw&b=2&a=1&fbclid=z#topo");
    assertThat(url.value())
        .isEqualTo("https://ge.globo.com/sp/futebol/times/sao-paulo/noticia/x.ghtml?a=1&b=2");
  }

  @Test
  void mesmaNoticiaComParametrosDiferentesTemMesmoHash() {
    assertThat(CanonicalUrl.of("https://uol.com.br/a?utm_medium=rss").hash())
        .isEqualTo(CanonicalUrl.of("http://www.uol.com.br/a/").hash())
        .hasSize(64);
  }

  @Test
  void mantemPortaNaoPadrao() {
    assertThat(CanonicalUrl.of("http://localhost:8089/feed").value())
        .isEqualTo("https://localhost:8089/feed");
  }

  @Test
  void rejeitaUrlSemHttp() {
    assertThatThrownBy(() -> CanonicalUrl.of("ftp://x.com/a"))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> CanonicalUrl.of("não é url"))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
