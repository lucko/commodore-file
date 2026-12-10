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

import com.mojang.brigadier.arguments.*;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CommodoreFileReaderTest {

    private static final String TIME = String.join("\n",
            "time {",
            "  set {",
            "    day;",
            "    noon;",
            "    time brigadier:integer;",
            "  }",
            "  add {",
            "    time brigadier:integer;",
            "  }",
            "}");

    private static LiteralCommandNode<Object> parse(String s) throws IOException {
        return CommodoreFileReader.INSTANCE.parse(new StringReader(s));
    }

    private static Set<String> setOf(String... values) {
        return new HashSet<>(Arrays.asList(values));
    }

    private static Set<String> childNames(CommandNode<?> node) {
        return node.getChildren().stream().map(CommandNode::getName).collect(Collectors.toSet());
    }

    @Mock ArgumentTypeParser first;
    @Mock ArgumentTypeParser second;

    @Test
    void parsesTimeExample() throws IOException {
        LiteralCommandNode<Object> root = parse(TIME);
        assertEquals("time", root.getLiteral());
        assertEquals(setOf("add", "set"), childNames(root));

        CommandNode<Object> set = root.getChild("set");
        assertInstanceOf(LiteralCommandNode.class, set);
        assertEquals(setOf("day", "noon", "time"), childNames(set));
        assertInstanceOf(LiteralCommandNode.class, set.getChild("day"));

        ArgumentCommandNode<?, ?> time = assertInstanceOf(ArgumentCommandNode.class, set.getChild("time"));
        assertInstanceOf(IntegerArgumentType.class, time.getType());
        assertTrue(time.getChildren().isEmpty());
    }

    @Test
    void parsesSingleLiteral() throws IOException {
        LiteralCommandNode<Object> root = parse("foo;");
        assertEquals("foo", root.getLiteral());
        assertTrue(root.getChildren().isEmpty());
    }

    @Test
    void emptyBlockIsAllowed() throws IOException {
        assertTrue(parse("foo {}").getChildren().isEmpty());
    }

    @Test
    void argumentNodesMayHaveChildren() throws IOException {
        LiteralCommandNode<Object> root = parse("foo { arg brigadier:bool { sub; } }");
        CommandNode<Object> arg = root.getChild("arg");
        assertInstanceOf(ArgumentCommandNode.class, arg);
        assertEquals(setOf("sub"), childNames(arg));
    }

    @Test
    void commentsAreIgnored() throws IOException {
        LiteralCommandNode<Object> root = parse("// header\nfoo { /* x */ bar; // trailing\n}");
        assertEquals(setOf("bar"), childNames(root));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "arg brigadier:integer;",           // root is not a literal
            "foo",                              // missing terminator
            "foo { bar; ",                      // unterminated block
            "foo; extra;",                      // trailing content
            "foo { bar baz; }",                 // argument type without namespace
            "foo { bar a:b:c; }",               // too many key parts
            "foo { bar unknown:type; }",        // no parser handles it
            "foo { bar brigadier:string; }",    // missing string type
            "foo { bar brigadier:integer x; }", // bad number
            "foo { bar brigadier:integer 1 2 3; }" // extra token before ';'
    })
    void invalidInputFailsWithIoException(String input) {
        IOException e = assertThrows(IOException.class, () -> parse(input));
        assertInstanceOf(ParseException.class, e.getCause());
    }

    @Test
    void parseExceptionMessageContainsLine() {
        IOException e = assertThrows(IOException.class, () -> parse("foo {\n\n bar baz;\n}"));
        assertTrue(e.getCause().getMessage().contains("(at line 3)"), e.getCause().getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"foo \"bar\";", "foo / bar;"})
    void lexerErrorsSurfaceAsIoException(String input) {
        IOException e = assertThrows(IOException.class, () -> parse(input));
        assertInstanceOf(ParseException.class, e.getCause());
    }

    @Test
    void emptyInputFails() {
        assertThrows(IOException.class, () -> parse(""));
    }

    @Test
    void parsesFromInputStream() throws IOException {
        LiteralCommandNode<Object> root = CommodoreFileReader.INSTANCE.parse(
                new ByteArrayInputStream(TIME.getBytes(StandardCharsets.UTF_8)));
        assertEquals("time", root.getLiteral());
    }

    @Test
    void inputStreamIsReadAsUtf8() throws IOException {
        LiteralCommandNode<Object> root = CommodoreFileReader.INSTANCE.parse(
                new ByteArrayInputStream("日本 { é; }".getBytes(StandardCharsets.UTF_8)));
        assertEquals("日本", root.getLiteral());
        assertEquals(setOf("é"), childNames(root));
    }

    @Test
    void parsesFromPathAndFile(@TempDir Path dir) throws IOException {
        Path path = dir.resolve("time.commodore");
        Files.write(path, TIME.getBytes(StandardCharsets.UTF_8));

        assertEquals("time", CommodoreFileReader.INSTANCE.parse(path).getLiteral());
        File file = path.toFile();
        assertEquals("time", CommodoreFileReader.INSTANCE.parse(file).getLiteral());
    }

    @Test
    void missingFileThrowsIoException(@TempDir Path dir) {
        assertThrows(IOException.class, () -> CommodoreFileReader.INSTANCE.parse(dir.resolve("nope.commodore")));
    }

    @Test
    void readerWithoutParsersRejectsArguments() {
        CommodoreFileReader reader = CommodoreFileReader.builder().build();
        assertThrows(IOException.class, () -> reader.parse(new StringReader("foo { a brigadier:bool; }")));
    }

    @Test
    void readerWithoutParsersStillParsesLiterals() throws IOException {
        CommodoreFileReader reader = CommodoreFileReader.builder().build();
        assertEquals(setOf("a"), childNames(reader.parse(new StringReader("foo { a; }"))));
    }

    @Test
    void builderRejectsNullParser() {
        assertThrows(NullPointerException.class, () -> CommodoreFileReader.builder().withArgumentTypeParser(null));
    }

    @Test
    void firstMatchingParserWins() throws Exception {
        when(this.first.canParse(anyString(), anyString())).thenReturn(false);
        when(this.second.canParse("custom", "thing")).thenReturn(true);
        doReturn(StringArgumentType.word()).when(this.second).parse(eq("custom"), eq("thing"), any(TokenStream.class));

        CommodoreFileReader reader = CommodoreFileReader.builder()
                .withArgumentTypeParser(this.first)
                .withArgumentTypeParser(this.second)
                .build();

        LiteralCommandNode<Object> root = reader.parse(new StringReader("foo { a custom:thing; }"));
        ArgumentCommandNode<?, ?> a = assertInstanceOf(ArgumentCommandNode.class, root.getChild("a"));
        assertEquals(StringArgumentType.StringType.SINGLE_WORD, ((StringArgumentType) a.getType()).getType());
        verify(this.first, never()).parse(anyString(), anyString(), any());
    }

    @Test
    void customParserCanConsumeTokens() throws Exception {
        List<String> seen = new ArrayList<>();
        ArgumentTypeParser custom = new ArgumentTypeParser() {
            @Override
            public boolean canParse(String namespace, String name) {
                return namespace.equals("x");
            }

            @Override
            public ArgumentType<?> parse(String namespace, String name, TokenStream tokens) {
                while (tokens.peek() instanceof Token.StringToken) {
                    seen.add(((Token.StringToken) tokens.next()).getString());
                }
                return BoolArgumentType.bool();
            }
        };
        CommodoreFileReader reader = CommodoreFileReader.builder().withArgumentTypeParser(custom).build();
        reader.parse(new StringReader("foo { a x:y p q r; }"));
        assertEquals(Arrays.asList("p", "q", "r"), seen);
    }

    @Test
    void parserFailureIsWrapped() throws Exception {
        when(this.first.canParse(anyString(), anyString())).thenReturn(true);
        when(this.first.parse(anyString(), anyString(), any(TokenStream.class)))
                .thenThrow(new ParseException("bad", 1));
        CommodoreFileReader reader = CommodoreFileReader.builder().withArgumentTypeParser(this.first).build();
        IOException e = assertThrows(IOException.class, () -> reader.parse(new StringReader("foo { a x:y; }")));
        assertInstanceOf(ParseException.class, e.getCause());
    }
}
