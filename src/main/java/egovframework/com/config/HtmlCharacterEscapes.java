package egovframework.com.config;

import com.fasterxml.jackson.core.SerializableString;
import com.fasterxml.jackson.core.io.CharacterEscapes;

public class HtmlCharacterEscapes extends CharacterEscapes {
	
	private static final long serialVersionUID = -6353236148390563705L;
	
	private final int[] asciiEscapes;

    public HtmlCharacterEscapes() {
        this.asciiEscapes = CharacterEscapes.standardAsciiEscapesForJSON();
        // HTML 엔티티로 값을 바꾸지 않고 JSON 파싱 시 원문으로 복원되는 유니코드 이스케이프를 쓴다.
        for (char ch : new char[] {'<', '>', '&', '"', '\'', '(', ')', '#'}) {
            this.asciiEscapes[ch] = CharacterEscapes.ESCAPE_STANDARD;
        }
    }

    @Override
    public int[] getEscapeCodesForAscii() {
    	// 26.03.04 KISA 보안취약점 조치
    	// private 배열의 복제본 반환 처리
        return asciiEscapes.clone();
    }

    @Override
    public SerializableString getEscapeSequence(int ch) {
        // ASCII는 위 표로 처리하며 그 외 문자에는 별도 변환이 없다.
        return null;
    }
}
