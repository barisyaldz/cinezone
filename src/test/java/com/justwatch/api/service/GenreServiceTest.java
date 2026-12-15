package com.justwatch.api.service;

import com.justwatch.api.repository.QuestRepository;
import com.justwatch.api.repository.VideoRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GenreServiceTest {

    @Mock private VideoRepository videoRepository;
    @Mock private QuestRepository questRepository;
    @Mock private AuditService auditService;
    @InjectMocks private GenreService genreService;

    @Test
    @DisplayName("yalnız tam eşleşen tür değişir: 'War' değişirken 'Warfare' bozulmaz")
    void onlyWholeNamesAreReplaced() {
        when(videoRepository.findAllDistinctGenres()).thenReturn(List.of("Drama, War", "Warfare, Drama", "Comedy"));
        when(videoRepository.updateGenre("Drama, War", "Drama, Savaş")).thenReturn(12);

        assertThat(genreService.replace(" war ", "Savaş")).isEqualTo(12);

        verify(videoRepository, times(1)).updateGenre(anyString(), anyString());
        verify(questRepository).updateGenre("war", "Savaş");
    }

    @Test
    @DisplayName("film yeni türe zaten sahipse tür iki kez yazılmaz")
    void existingTargetIsMerged() {
        assertThat(GenreService.replaceIn("Music, Drama, Musical", "Musical", "Music")).isEqualTo("Music, Drama");
    }

    @Test
    @DisplayName("boş ya da virgüllü ad reddedilir")
    void invalidNamesAreRejected() {
        assertThatThrownBy(() -> genreService.replace(" ", "X")).hasMessageContaining("Eski tür");
        assertThatThrownBy(() -> genreService.replace("X", "")).hasMessageContaining("Yeni tür");
        assertThatThrownBy(() -> genreService.replace("X", "A, B")).hasMessageContaining("virgül");
        verifyNoInteractions(videoRepository, questRepository);
    }
}
