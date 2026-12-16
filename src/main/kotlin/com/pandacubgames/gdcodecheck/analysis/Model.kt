package com.pandacubgames.gdcodecheck.analysis

/**
 * Cyclomatic complexity rank, identical to radon's `cc_rank` (which is what gdradon prints).
 */
enum class Rank(val minComplexity: Int, val maxComplexity: Int?, val description: String) {
    A(1, 5, "low risk - simple block"),
    B(6, 10, "low risk - well structured and stable block"),
    C(11, 20, "moderate risk - slightly complex block"),
    D(21, 30, "more than moderate risk - more complex block"),
    E(31, 40, "high risk - complex block, alarming"),
    F(41, null, "very high risk - error-prone, unstable block");

    companion object {
        fun of(complexity: Int): Rank = entries.last { complexity >= it.minComplexity || it == A }
    }
}

/** A construct that adds one to the complexity of the function it is in. */
enum class DecisionKind(val keyword: String) {
    IF("if"),
    ELIF("elif"),
    WHILE("while"),
    FOR("for"),
    MATCH("match"),
    MATCH_BRANCH("match branch"),
}

/**
 * @property offset offset of the first character of the construct in the analysed text
 * @property endOffset offset just past the header of the construct (its keyword or pattern)
 * @property line 1-based line number
 */
data class DecisionPoint(
    val kind: DecisionKind,
    val offset: Int,
    val endOffset: Int,
    val line: Int,
)

/** A function or a class: the two kinds of block gdradon reports a score for. */
sealed interface Block {
    val name: String

    /** Offset where the declaration starts: `func`, `static` or `class`. */
    val offset: Int

    /** Offset of the declared name. */
    val nameOffset: Int
    val nameEndOffset: Int

    /** 1-based line and 0-based column of [offset], formatted the way gdradon prints them. */
    val line: Int
    val column: Int

    val complexity: Int
    val rank: Rank get() = Rank.of(complexity)

    /** The letter gdradon prints in front of the block. */
    val letter: Char
}

data class FunctionBlock(
    override val name: String,
    override val offset: Int,
    override val nameOffset: Int,
    override val nameEndOffset: Int,
    override val line: Int,
    override val column: Int,
    /** Name of the inner class the function is declared in, or `null` for a function of the script itself. */
    val className: String?,
    val decisionPoints: List<DecisionPoint>,
) : Block {
    override val complexity: Int get() = 1 + decisionPoints.size
    override val letter: Char get() = 'F'
}

data class ClassBlock(
    override val name: String,
    override val offset: Int,
    override val nameOffset: Int,
    override val nameEndOffset: Int,
    override val line: Int,
    override val column: Int,
    val methods: List<FunctionBlock>,
    val innerClasses: List<ClassBlock>,
) : Block {
    /** Radon's "real complexity": one plus the complexity of every method. */
    val totalComplexity: Int get() = 1 + methods.sumOf { it.complexity }

    /**
     * Radon's class score: the average method complexity, plus one when there is more than one
     * method. A class without methods scores 1.
     */
    override val complexity: Int
        get() = if (methods.isEmpty()) totalComplexity
        else totalComplexity / methods.size + (if (methods.size > 1) 1 else 0)

    override val letter: Char get() = 'C'
}

/**
 * Result of analysing one GDScript file.
 *
 * @property functions functions declared directly in the script
 * @property classes inner classes declared directly in the script
 */
data class FileReport(
    val functions: List<FunctionBlock>,
    val classes: List<ClassBlock>,
) {
    /** Every function and class in the file, however deeply nested, in source order. */
    val allBlocks: List<Block> by lazy {
        val result = ArrayList<Block>(functions)
        fun visit(cls: ClassBlock) {
            result += cls
            result += cls.methods
            cls.innerClasses.forEach(::visit)
        }
        classes.forEach(::visit)
        result.sortBy { it.offset }
        result
    }

    /** Every function in the file, including the methods of inner classes, in source order. */
    val allFunctions: List<FunctionBlock> get() = allBlocks.filterIsInstance<FunctionBlock>()

    /**
     * The blocks `gdradon cc` prints for the file, in the order it prints them: the functions of
     * the script, then each inner class followed by its methods. Classes nested inside inner
     * classes are not part of gdradon's output.
     */
    val gdradonBlocks: List<Block>
        get() = functions + classes.flatMap { listOf(it) + it.methods }

    companion object {
        val EMPTY = FileReport(emptyList(), emptyList())
    }
}
