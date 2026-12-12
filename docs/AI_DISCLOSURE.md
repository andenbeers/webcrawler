# Generative AI disclosure

Tool used: Claude Code (Anthropic).

AI was used to generate all the JUnit tests and test data, and was used for
debugging and assisting in the complexity and design docs. 

## How it was checked

`mvn test`: 187 tests pass. AI wrote the tests too, so they are not an
independent check.

## What I reviewed or changed myself

I reviewed all the generated output, and didn't need to change most of it, besides the test data I revised to fit the specifications a little better.
