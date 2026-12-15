package com.justwatch.api.service;

import com.justwatch.api.model.Video;
import com.justwatch.api.repository.VideoRepository;
import com.justwatch.api.support.Fixtures;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Film listeleme / arama.
 *
 * Kritik nokta: sayfa boyutu ve sıralama DOĞRUDAN istemciden gelir. Sınır
 * konmazsa "size=100000" tek istekle tüm tabloyu belleğe alır; sıralama
 * alanı süzülmezse istemci rastgele bir kolon adı gönderip sorguyu
 * patlatabilir. Aşağıdaki testler bu iki kapıyı sabitler.
 */
@ExtendWith(MockitoExtension.class)
class VideoBrowseServiceTest {

    @Mock private VideoRepository videoRepository;

    @InjectMocks private VideoBrowseService videoBrowseService;

    private Pageable capturePageableFromFindAll() {
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(videoRepository).findAll(pageable.capture());
        return pageable.getValue();
    }

    private void stubFindAll() {
        when(videoRepository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));
    }

    @Nested
    @DisplayName("sayfalama sınırları")
    class Paging {

        @Test
        @DisplayName("parametre verilmezse varsayılan sayfa 0 ve boyut 20 kullanılır")
        void defaultsAreAppliedWhenNothingIsGiven() {
            stubFindAll();

            videoBrowseService.browse(null, null, null, null, null);

            Pageable p = capturePageableFromFindAll();
            assertThat(p.getPageNumber()).isZero();
            assertThat(p.getPageSize()).isEqualTo(20);
        }

        @ParameterizedTest(name = "size={0} -> {1}")
        @CsvSource({"1, 1", "50, 50", "100, 100", "101, 100", "100000, 100"})
        @DisplayName("sayfa boyutu 100 ile sınırlanır (tek istekle tüm tablo çekilemez)")
        void pageSizeIsCappedAtHundred(int requested, int expected) {
            stubFindAll();

            videoBrowseService.browse(null, null, 0, requested, null);

            assertThat(capturePageableFromFindAll().getPageSize()).isEqualTo(expected);
        }

        @ParameterizedTest(name = "size={0}")
        @ValueSource(ints = {0, -1, -999})
        @DisplayName("sıfır veya negatif boyut en az 1'e çekilir (PageRequest patlamaz)")
        void nonPositiveSizeBecomesOne(int requested) {
            stubFindAll();

            videoBrowseService.browse(null, null, 0, requested, null);

            assertThat(capturePageableFromFindAll().getPageSize()).isEqualTo(1);
        }

        @ParameterizedTest(name = "page={0}")
        @ValueSource(ints = {-1, -50})
        @DisplayName("negatif sayfa numarası 0'a çekilir")
        void negativePageBecomesZero(int requested) {
            stubFindAll();

            videoBrowseService.browse(null, null, requested, 20, null);

            assertThat(capturePageableFromFindAll().getPageNumber()).isZero();
        }
    }

    @Nested
    @DisplayName("siralama")
    class Sorting {

        @Test
        @DisplayName("varsayılan sıralama en yeniden eskiye")
        void defaultSortIsNewestFirst() {
            stubFindAll();

            videoBrowseService.browse(null, null, null, null, null);

            assertThat(capturePageableFromFindAll().getSort())
                    .isEqualTo(Sort.by(Sort.Direction.DESC, "createdAt"));
        }

        @ParameterizedTest(name = "sort={0}")
        @CsvSource({"rating, rating, DESC", "title, title, ASC", "newest, createdAt, DESC"})
        @DisplayName("izin verilen sıralama anahtarları doğru kolona çevrilir")
        void allowedSortKeysMapToColumns(String key, String property, String direction) {
            stubFindAll();

            videoBrowseService.browse(null, null, null, null, key);

            assertThat(capturePageableFromFindAll().getSort())
                    .isEqualTo(Sort.by(Sort.Direction.valueOf(direction), property));
        }

        @Test
        @DisplayName("büyük/küçük harf ve boşluk farkı sıralamayı bozmaz")
        void sortKeyIsCaseAndWhitespaceInsensitive() {
            stubFindAll();

            videoBrowseService.browse(null, null, null, null, "  RaTiNg  ");

            assertThat(capturePageableFromFindAll().getSort())
                    .isEqualTo(Sort.by(Sort.Direction.DESC, "rating"));
        }

        @ParameterizedTest(name = "sort={0}")
        @ValueSource(strings = {"password", "id; drop table videos", "createdAt", "unknown"})
        @DisplayName("GÜVENLİK: izin listesinde olmayan sıralama alanı reddedilir, sorguya geçmez")
        void unknownSortKeyIsRejected(String key) {
            assertThatThrownBy(() -> videoBrowseService.browse(null, null, null, null, key))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("İzin verilenler: newest, rating, title");

            verifyNoInteractions(videoRepository);
        }
    }

    @Nested
    @DisplayName("filtre seçimi")
    class FilterSelection {

        @Test
        @DisplayName("filtre yoksa tüm kayıtlar sorgusu kullanılır")
        void noFilterUsesFindAll() {
            stubFindAll();

            videoBrowseService.browse(null, null, null, null, null);

            verify(videoRepository).findAll(any(Pageable.class));
        }

        @Test
        @DisplayName("sadece arama metni verilirse başlık sorgusu kullanılır")
        void queryOnlyUsesTitleQuery() {
            when(videoRepository.findByTitleContainingIgnoreCase(eq("matrix"), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of(Fixtures.video(1L, "The Matrix"))));

            assertThat(videoBrowseService.browse("matrix", null, null, null, null).getContent())
                    .extracting(Video::getTitle).containsExactly("The Matrix");

            verify(videoRepository, never()).findAll(any(Pageable.class));
        }

        @Test
        @DisplayName("sadece tür verilirse tür sorgusu kullanılır")
        void genreOnlyUsesGenreQuery() {
            when(videoRepository.findByGenreIgnoreCase(eq("Action"), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of()));

            videoBrowseService.browse(null, "Action", null, null, null);

            verify(videoRepository).findByGenreIgnoreCase(eq("Action"), any(Pageable.class));
            verify(videoRepository, never()).findAll(any(Pageable.class));
        }

        @Test
        @DisplayName("metin ve tür birlikte verilirse TEK birleşik sorgu atılır")
        void queryAndGenreUseASingleCombinedQuery() {
            when(videoRepository.findByTitleContainingIgnoreCaseAndGenreIgnoreCase(
                    eq("matrix"), eq("Action"), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of()));

            videoBrowseService.browse("matrix", "Action", null, null, null);

            verify(videoRepository).findByTitleContainingIgnoreCaseAndGenreIgnoreCase(
                    eq("matrix"), eq("Action"), any(Pageable.class));
            verifyNoMoreInteractions(videoRepository);
        }

        @Test
        @DisplayName("filtreler baştaki/sondaki boşluklardan arındırılır")
        void filtersAreTrimmed() {
            when(videoRepository.findByTitleContainingIgnoreCase(eq("matrix"), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of()));

            videoBrowseService.browse("   matrix   ", null, null, null, null);

            verify(videoRepository).findByTitleContainingIgnoreCase(eq("matrix"), any(Pageable.class));
        }

        @ParameterizedTest(name = "query=[{0}]")
        @ValueSource(strings = {"", "   ", "\t"})
        @DisplayName("boş veya sadece boşluktan oluşan filtre YOK sayılır (tüm tabloyu boşuna süzmez)")
        void blankFiltersAreIgnored(String blank) {
            stubFindAll();

            videoBrowseService.browse(blank, blank, null, null, null);

            verify(videoRepository).findAll(any(Pageable.class));
            verify(videoRepository, never()).findByTitleContainingIgnoreCase(any(), any(Pageable.class));
            verify(videoRepository, never()).findByGenreIgnoreCase(any(), any(Pageable.class));
        }
    }
}
