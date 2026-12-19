# MicroJava Compiler

A compiler for **MicroJava**, a small Java-like language, that translates source programs into bytecode for the MicroJava Virtual Machine (MJVM).

Built as the project for the *Compiler Construction 1* course (Programski prevodioci 1) at the School of Electrical Engineering, University of Belgrade.

## What it does

The compiler works in four phases:

1. **Lexical analysis**: a JFlex-generated lexer (`spec/mjlexer.flex`)
2. **Syntax analysis**: a CUP-generated LALR parser that builds an abstract syntax tree (`spec/mjparser.cup`), with error recovery for syntax errors
3. **Semantic analysis**: type checking, scope and symbol table management, and error reporting (`SemAnalyzer.java`)
4. **Code generation**: emits MJVM bytecode into an `.obj` file (`CodeGenerator.java`)

The main class `Compiler` (`test/rs/ac/bg/etf/pp1/Compiler.java`) runs all four phases: it parses `test/program.mj`, prints the AST and the symbol table, and writes `test/program.obj` if there are no errors.

### Supported language features

- Global and local variables, constants, one-dimensional arrays of built-in types (`int`, `char`, `bool`)
- Arithmetic and logical expressions (`&&`, `||`), ternary operator
- Control flow: `if`/`else`, `for` loops, `break`, `continue`
- Global function calls with parameter checking
- Built-in `read`, `print`, `new`, `length`
- `array.findAny(value)`: returns whether an element exists in the array
- `array.map(x => expression)`: produces a new array by applying an expression to each element

## Project structure

```
spec/        Lexer (.flex) and parser (.cup) specifications
src/         Semantic analyzer, code generator and helper classes
test/        Compiler.java (main entry point) and MicroJava test programs
             with expected stdout (.out) and stderr (.err)
config/      log4j configuration
build.xml    Ant targets for generating the lexer/parser and compiling
```

The lexer (`Yylex`), parser (`MJParser`), `sym` and AST node classes are **generated** from the specifications by the Ant build, so they are not committed.

## Tests

The `test/` folder contains programs that cover correct programs and error cases:

| Test | Covers |
|------|--------|
| `test01_ispravan` | Arithmetic, arrays, if-else, for loops with break/continue, ternary operator, logical expressions, function calls |
| `test02_findany` | `findAny` on `int` and `char` arrays |
| `test03_sem_greske` | Detection of semantic errors |
| `test04_sintaksne_greske` | Syntax errors and parser error recovery |
| `test05_map` | `map` with a lambda-style expression |

Each `.mj` file has matching `.out` and `.err` files with the expected output.

## Building and running

Requirements: JDK 8 and Apache Ant.

The build depends on libraries provided by the course (see `lib/README.md`), which are not included in this repository.

```bash
ant compile                      # generates lexer, parser and AST classes, then compiles
java -cp "bin:lib/*" rs.ac.bg.etf.pp1.Compiler > out.txt 2> err.txt
java -cp lib/mj-runtime-1.1.jar rs.etf.pp1.mj.runtime.Run test/program.obj
java -cp lib/mj-runtime-1.1.jar rs.etf.pp1.mj.runtime.disasm test/program.obj
```

## Tech

Java, JFlex, CUP (AST extension), Ant, log4j
