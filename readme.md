# Kord, a Rope Implementation for Kotlin

[![Documentation](https://github.com/oldwomanjosiah/kord/actions/workflows/docs.yml/badge.svg?label=Read)](https://oldwomanjosiah.github.io/kord/)

Ropes are a data-structure which can be used for efficient editing of large blocks of text. This implementation is
primarily based off of the [Implicit Treap][treap], a data-structure which combines a Binary Tree and a Heap to allow
for converging to a balanced tree over the course of an edit session without explicit rebalancing. This allows for the
maximal re-use of un-edited sections of the Rope, while still being safe for concurrent modification.

`Kord`s are immutable: an edit returns a new one, and leaves the original as it was. Several edits can be made at once with
`edit`, where each one applies to the result of the edit before it. Calling `track()` first also gives you a `SourceMap`,
for finding where the original text ended up.

```kotlin
val original = kordOf(
    """
    fun greet() {
        println("Hello")
    }
    """.trimIndent()
)

val (sourceMap, edited) = original.track().edit {
    // Lines and columns are 0-indexed
    insert(positionToIndex(Position(line = 0, column = 10)), "name: String")

    val hello = positionToIndex(Position(line = 1, column = 13))
    replace(hello..<hello + 5, "Hello, \$name!")

    // Without an index, this inserts at the end
    insert("\n\nfun main() = greet(\"Kord\")")
}

println(edited)
// fun greet(name: String) {
//     println("Hello, $name!")
// }
//
// fun main() = greet("Kord")

// Find where the closing brace of `greet` moved to
val brace = original.positionToIndex(Position(line = 2, column = 0))
println(edited[sourceMap.remapIndex(brace)]) // }
```

### AI Policy

The strong majority of this project was hand-written, using LLMs for code review only. This policy was relaxed for
specifically the Unit Tests, the chunk/line iterators, and the content equality checks. I do not personally have
anything against AI usage, but I had
not implemented a treap or any other form of rope DS before, so I felt it prudent to get my hands dirty with this one.

You can read more on my personal policies [here](https://garden.oldwomanjosiah.com/AI+Constitution).

[treap]: https://en.wikipedia.org/wiki/Treap