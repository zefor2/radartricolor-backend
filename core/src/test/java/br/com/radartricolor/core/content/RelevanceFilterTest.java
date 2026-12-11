package br.com.radartricolor.core.content;

import static br.com.radartricolor.core.content.Keyword.Polarity.EXCLUDE;
import static br.com.radartricolor.core.content.Keyword.Polarity.INCLUDE;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class RelevanceFilterTest {

  private final RelevanceFilter filter =
      new RelevanceFilter(
          List.of(
              new Keyword("São Paulo", INCLUDE),
              new Keyword("São Paulo FC", INCLUDE),
              new Keyword("SPFC", INCLUDE),
              new Keyword("Morumbis", INCLUDE),
              new Keyword("Prefeitura de São Paulo", EXCLUDE),
              new Keyword("Tricolor gaúcho", EXCLUDE)));

  @Test
  void aceitaNoticiaDoClubeSemAcentoEComCaixaDiferente() {
    assertThat(filter.accept("SAO PAULO FC anuncia reforço", null)).isTrue();
    assertThat(filter.accept("Treino no CT", "O spfc treinou hoje")).isTrue();
  }

  @Test
  void rejeitaNoticiaDaCidade() {
    assertThat(filter.accept("Prefeitura de São Paulo anuncia obras", "Trânsito muda")).isFalse();
  }

  @Test
  void aceitaJogoContraOutroTricolor() {
    assertThat(filter.accept("São Paulo vence o Tricolor gaúcho no Morumbis", null)).isTrue();
  }

  @Test
  void rejeitaTextoSemTermo() {
    assertThat(filter.accept("Palmeiras empata", "Jogo no Allianz")).isFalse();
  }

  @Test
  void casaSoPalavraInteira() {
    assertThat(filter.accept("Pesquisa SPFCX", null)).isFalse();
  }

  @Test
  void fonteConfiavelPulaOFiltro() {
    var item =
        new RawItem(
            "spfc",
            ContentType.NEWS,
            "1",
            "https://saopaulofc.net/a",
            "Treino de hoje",
            null,
            null,
            null,
            null,
            true,
            null,
            null);
    assertThat(filter.accept(item)).isTrue();
  }
}
