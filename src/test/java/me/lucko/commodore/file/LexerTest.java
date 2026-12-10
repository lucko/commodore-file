/*
 * This file is part of commodore, licensed under the MIT License.
 *
 *  Copyright (c) lucko (Luck) <luck@lucko.me>
 *  Copyright (c) contributors
 *
 *  Permission is hereby granted, free of charge, to any person obtaining a copy
 *  of this software and associated documentation files (the "Software"), to deal
 *  in the Software without restriction, including without limitation the rights
 *  to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 *  copies of the Software, and to permit persons to whom the Software is
 *  furnished to do so, subject to the following conditions:
 *
 *  The above copyright notice and this permission notice shall be included in all
 *  copies or substantial portions of the Software.
 *
 *  THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 *  IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 *  FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 *  AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 *  LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 *  OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 *  SOFTWARE.
 */

package me.lucko.commodore.file;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LexerTest {

    private static List<Object> lex(String input) {
        Lexer lexer = new Lexer(new StringReader(input));
        List<Object> out = new ArrayList<>();
        while (lexer.hasNext()) {
            Token token = lexer.next();
            out.add(token instanceof Token.StringToken ? ((Token.StringToken) token).getString() : token);
        }
        return out;
    }

    @Test
    void emptyInputYieldsOnlyEof() {
        assertEquals(Collections.singletonList(Token.ConstantToken.EOF), lex(""));
        assertEquals(Collections.singletonList(Token.ConstantToken.EOF), lex("  \n\t "));
    }

    @Test
    void punctuationAndWords() {
        assertEquals(Arrays.asList(
                "a", Token.ConstantToken.OPEN_BRACKET,
                "b", "brigadier:integer", Token.ConstantToken.SEMICOLON,
                Token.ConstantToken.CLOSE_BRACKET, Token.ConstantToken.EOF
        ), lex("a { b brigadier:integer; }"));
    }

    @Test
    void punctuationNeedsNoWhitespace() {
        assertEquals(Arrays.asList(
                "a", Token.ConstantToken.OPEN_BRACKET, "b", Token.ConstantToken.SEMICOLON,
                Token.ConstantToken.CLOSE_BRACKET, Token.ConstantToken.EOF
        ), lex("a{b;}"));
    }

    @Test
    void commentsAreSkipped() {
        assertEquals(Arrays.asList("a", Token.ConstantToken.SEMICOLON, "b", Token.ConstantToken.EOF),
                lex("a; // line comment\n/* block\ncomment */ b"));
    }

    @Test
    void commentsMayDirectlyFollowTokens() {
        assertEquals(Arrays.asList("a", Token.ConstantToken.SEMICOLON, Token.ConstantToken.EOF),
                lex("a;// trailing"));
    }

    @Test
    void peekDoesNotConsume() {
        Lexer lexer = new Lexer(new StringReader("a;"));
        assertSame(lexer.peek(), lexer.peek());
        assertSame(lexer.peek(), lexer.next());
        assertSame(Token.ConstantToken.SEMICOLON, lexer.next());
    }

    @Test
    void noTokensAfterEof() {
        Lexer lexer = new Lexer(new StringReader(""));
        assertSame(Token.ConstantToken.EOF, lexer.next());
        assertFalse(lexer.hasNext());
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"quoted\"", "a / b", "\u007F"})
    void unsupportedCharactersFail(String input) {
        RuntimeException e = assertThrows(RuntimeException.class, () -> lex(input));
        assertInstanceOf(ParseException.class, e.getCause());
    }

    @ParameterizedTest
    @ValueSource(strings = {"é", "日本", "ü_name"})
    void nonAsciiCharactersAreWordCharacters(String input) {
        assertEquals(Arrays.asList(input, Token.ConstantToken.EOF), lex(input));
    }

    @Test
    void exceptionsIncludeLineNumber() {
        ParseException e = new Lexer(new StringReader("a\nb\nc")).createException("boom");
        assertTrue(e.getMessage().startsWith("boom (at line "), e.getMessage());
    }

    @Test
    void exceptionWithCauseKeepsCause() {
        Lexer lexer = new Lexer(new StringReader(""));
        Throwable cause = new IllegalStateException();
        assertSame(cause, lexer.createException("m", cause).getCause());
        assertSame(cause, lexer.createException(cause).getCause());
    }
}
