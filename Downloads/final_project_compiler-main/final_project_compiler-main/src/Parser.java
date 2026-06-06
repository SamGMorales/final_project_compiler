import java.util.List;

public class Parser {
    private List<Token> tokens;
    private int pos;
    private ValidationResult result;

    public SelectStatement parse(List<Token> tokens, ValidationResult result) {
        this.tokens = tokens;
        this.pos = 0;
        this.result = result;
        SelectStatement statement = new SelectStatement();
        expect(TokenType.SELECT, "SYNTACTIC_EXPECTED_SELECT");
        parseColumns(statement);
        expect(TokenType.FROM, "SYNTACTIC_EXPECTED_FROM");
        Token table = expect(TokenType.IDENTIFIER, "SYNTACTIC_EXPECTED_TABLE");
        if (table != null) statement.table = table.lexeme;

        if (match(TokenType.WHERE)) {
            ConditionChain chain = new ConditionChain();
            boolean ok = parseWhereCondition(chain);
            while (ok && (check(TokenType.AND) || check(TokenType.OR))) {
                Token conn = advance();
                chain.connectors.add(conn.lexeme.toUpperCase());
                ok = parseWhereCondition(chain);
            }
            if (ok) {
                statement.where = chain;
            } else {
                while (!check(TokenType.EOF) && !check(TokenType.SEMICOLON)) advance();
            }
        }

        if (check(TokenType.SEMICOLON)) advance();
        if (!check(TokenType.EOF)) {
            result.diagnostics.add(new Diagnostic("SYNTACTIC_UNEXPECTED_TOKEN", "Token inesperado: " + current().lexeme, current().span));
        }
        return statement;
    }

    private boolean parseWhereCondition(ConditionChain chain) {
        if (!check(TokenType.IDENTIFIER)) {
            result.diagnostics.add(new Diagnostic(
                "SYNTACTIC_EXPECTED_WHERE_OPERAND",
                "Se esperaba columna en condición WHERE.",
                current().span));
            return false;
        }
        Token colToken = advance();

        if (!isOperator(current().type)) {
            result.diagnostics.add(new Diagnostic(
                "SYNTACTIC_EXPECTED_WHERE_OPERAND",
                "Se esperaba operador en condición WHERE.",
                current().span));
            return false;
        }
        Token opToken = advance();

        if (!isLiteral(current().type)) {
            result.diagnostics.add(new Diagnostic(
                "SYNTACTIC_EXPECTED_WHERE_OPERAND",
                "Se esperaba literal en condición WHERE.",
                current().span));
            return false;
        }
        Token litToken = advance();

        chain.conditions.add(new WhereCondition(
            colToken.lexeme,
            operatorString(opToken.type),
            litToken.lexeme,
            literalTypeOf(litToken.type),
            colToken.span,
            opToken.span,
            litToken.span));
        return true;
    }

    private boolean isOperator(TokenType type) {
        return type == TokenType.EQUAL || type == TokenType.GREATER || type == TokenType.LESS
            || type == TokenType.GREATER_EQUAL || type == TokenType.LESS_EQUAL || type == TokenType.NOT_EQUAL;
    }

    private boolean isLiteral(TokenType type) {
        return type == TokenType.NUMBER || type == TokenType.STRING
            || type == TokenType.TRUE || type == TokenType.FALSE;
    }

    private String operatorString(TokenType type) {
        if (type == TokenType.EQUAL) return "=";
        if (type == TokenType.GREATER) return ">";
        if (type == TokenType.LESS) return "<";
        if (type == TokenType.GREATER_EQUAL) return ">=";
        if (type == TokenType.LESS_EQUAL) return "<=";
        if (type == TokenType.NOT_EQUAL) return "<>";
        return "";
    }

    private LiteralType literalTypeOf(TokenType type) {
        if (type == TokenType.NUMBER) return LiteralType.NUMBER;
        if (type == TokenType.STRING) return LiteralType.STRING;
        if (type == TokenType.TRUE || type == TokenType.FALSE) return LiteralType.BOOLEAN;
        return LiteralType.UNKNOWN;
    }

    private void parseColumns(SelectStatement statement) {
        if (match(TokenType.STAR)) {
            statement.columns.add("*");
            return;
        }
        Token first = expect(TokenType.IDENTIFIER, "SYNTACTIC_EXPECTED_COLUMN");
        if (first != null) statement.columns.add(first.lexeme);
        while (match(TokenType.COMMA)) {
            Token next = expect(TokenType.IDENTIFIER, "SYNTACTIC_EXPECTED_COLUMN");
            if (next != null) statement.columns.add(next.lexeme);
        }
    }

    private Token expect(TokenType type, String code) {
        if (check(type)) return advance();
        result.diagnostics.add(new Diagnostic(code, "Se esperaba " + type + " y se encontró " + current().type, current().span));
        return null;
    }

    private boolean match(TokenType type) { if (check(type)) { advance(); return true; } return false; }
    private boolean check(TokenType type) { return current().type == type; }
    private Token current() { return tokens.get(pos); }
    private Token advance() { return tokens.get(pos++); }
}
