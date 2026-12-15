package com.justwatch.api.service;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Model gelene kadar kullanılan "gereksiz yorum" kuralları. Yanlış pozitif gerçek bir
 * yorumu görevden düşürür; bu yüzden ikinci liste en az birinci kadar önemli.
 */
class RuleBasedCommentQualityClassifierTest {

    private final RuleBasedCommentQualityClassifier classifier = new RuleBasedCommentQualityClassifier();

    @ParameterizedTest(name = "\"{0}\" gereksiz")
    @ValueSource(strings = {"aaaaa", "AAAAAAAA", "a a a a a", "abababab", "asdasdasd", "hahahaha",
            "sdfghjkl", "..........", "!!!", "123456", "😀😀😀", "x", "aaaaaab"})
    void flagsObviousSpam(String text) {
        CommentQualityClassifier.Verdict v = classifier.classify(text);
        assertThat(v.lowQuality()).isTrue();
        assertThat(v.reason()).isNotBlank();
        assertThat(v.source()).isEqualTo("rules-v1");
    }

    @ParameterizedTest(name = "\"{0}\" geçerli")
    @ValueSource(strings = {"iyi", "ok", "harika film", "Sonu çok etkileyiciydi",
            "Keanu Reeves efsane", "10/10 kesinlikle izleyin", "Çok sıkıcı, yarıda bıraktım",
            "Mükemmel ötesi", "Neo!"})
    void keepsRealComments(String text) {
        assertThat(classifier.classify(text).lowQuality()).isFalse();
    }
}
