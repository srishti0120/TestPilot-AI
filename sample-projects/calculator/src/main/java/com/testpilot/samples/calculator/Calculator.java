package com.testpilot.samples.calculator;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Calculator with various operations and intentional bugs for testing.
 * Bugs include:
 * - divide by zero handling returns wrong value
 * - modulo with negative numbers
 * - factorial overflow
 * - null handling in list operations
 */
public class Calculator {

    /**
     * Adds two integers.
     * @param a first operand
     * @param b second operand
     * @return sum
     */
    public int add(int a, int b) {
        return a + b;
    }

    /**
     * Subtracts b from a.
     * @param a first operand
     * @param b second operand
     * @return difference
     */
    public int subtract(int a, int b) {
        return a - b;
    }

    /**
     * Multiplies two integers.
     * @param a first operand
     * @param b second operand
     * @return product
     */
    public int multiply(int a, int b) {
        return a * b;
    }

    /**
     * Divides a by b.
     * BUG: Returns 0 instead of throwing exception for divide by zero.
     * @param a dividend
     * @param b divisor
     * @return quotient
     * @throws ArithmeticException if b is zero
     */
    public int divide(int a, int b) {
        if (b == 0) {
            // BUG: Should throw ArithmeticException but returns 0
            return 0;
        }
        return a / b;
    }

    /**
     * Modulo operation.
     * BUG: Java's % operator can return negative results for negative dividends.
     * @param a dividend
     * @param b divisor
     * @return remainder
     */
    public int modulo(int a, int b) {
        if (b == 0) {
            throw new ArithmeticException("Modulo by zero");
        }
        return a % b;
    }

    /**
     * Computes a to the power of b.
     * @param a base
     * @param b exponent
     * @return a^b
     * @throws IllegalArgumentException if b is negative
     */
    public long power(int a, int b) {
        if (b < 0) {
            throw new IllegalArgumentException("Negative exponent not supported");
        }
        long result = 1;
        for (int i = 0; i < b; i++) {
            result *= a;
        }
        return result;
    }

    /**
     * Computes factorial of n.
     * BUG: No overflow protection - overflows silently for n > 20.
     * @param n non-negative integer
     * @return n!
     * @throws IllegalArgumentException if n is negative
     */
    public long factorial(int n) {
        if (n < 0) {
            throw new IllegalArgumentException("Factorial of negative number undefined");
        }
        if (n == 0 || n == 1) {
            return 1;
        }
        long result = 1;
        for (int i = 2; i <= n; i++) {
            result *= i;
        }
        return result;
    }

    /**
     * Computes square root using Newton's method.
     * @param n number to find square root of
     * @return approximate square root
     * @throws IllegalArgumentException if n is negative
     */
    public double sqrt(double n) {
        if (n < 0) {
            throw new IllegalArgumentException("Square root of negative number undefined");
        }
        if (n == 0) {
            return 0;
        }
        double x = n;
        double y = 1;
        double epsilon = 1e-10;
        while (x - y > epsilon) {
            x = (x + y) / 2;
            y = n / x;
        }
        return x;
    }

    /**
     * Calculates average of a list of numbers.
     * BUG: Returns 0 for empty list instead of throwing exception.
     * BUG: Null elements cause NPE.
     * @param numbers list of doubles
     * @return average
     */
    public double average(List<Double> numbers) {
        if (numbers == null || numbers.isEmpty()) {
            // BUG: Should throw exception for empty/null list
            return 0.0;
        }
        double sum = 0;
        for (Double num : numbers) {
            // BUG: Null elements cause NPE
            sum += num;
        }
        return sum / numbers.size();
    }

    /**
     * Finds maximum value in a list.
     * BUG: Returns null for empty list.
     * @param numbers list of integers
     * @return maximum value or null if empty
     */
    public Integer max(List<Integer> numbers) {
        if (numbers == null || numbers.isEmpty()) {
            return null;
        }
        Integer max = numbers.get(0);
        for (Integer num : numbers) {
            if (num != null && num > max) {
                max = num;
            }
        }
        return max;
    }

    /**
     * Checks if a number is prime.
     * @param n number to check
     * @return true if prime
     */
    public boolean isPrime(int n) {
        if (n <= 1) {
            return false;
        }
        if (n <= 3) {
            return true;
        }
        if (n % 2 == 0 || n % 3 == 0) {
            return false;
        }
        for (int i = 5; i * i <= n; i += 6) {
            if (n % i == 0 || n % (i + 2) == 0) {
                return false;
            }
        }
        return true;
    }

    /**
     * Calculates nth Fibonacci number (iterative).
     * @param n position (0-indexed)
     * @return nth Fibonacci number
     * @throws IllegalArgumentException if n is negative
     */
    public long fibonacci(int n) {
        if (n < 0) {
            throw new IllegalArgumentException("Fibonacci not defined for negative numbers");
        }
        if (n <= 1) {
            return n;
        }
        long a = 0;
        long b = 1;
        for (int i = 2; i <= n; i++) {
            long temp = a + b;
            a = b;
            b = temp;
        }
        return b;
    }

    /**
     * Evaluates a simple expression string (e.g., "2+3*4").
     * Supports +, -, *, / with proper precedence.
     * @param expression arithmetic expression
     * @return result
     * @throws IllegalArgumentException for invalid expressions
     */
    public double evaluate(String expression) {
        if (expression == null || expression.trim().isEmpty()) {
            throw new IllegalArgumentException("Expression cannot be empty");
        }
        // Simple implementation - delegate to BigDecimal for precision
        return new ExpressionEvaluator().evaluate(expression);
    }

    /**
     * Converts temperature between scales.
     * @param value temperature value
     * @param from source scale (C, F, K)
     * @param to target scale (C, F, K)
     * @return converted temperature
     * @throws IllegalArgumentException for invalid scales
     */
    public double convertTemperature(double value, String from, String to) {
        Objects.requireNonNull(from, "From scale cannot be null");
        Objects.requireNonNull(to, "To scale cannot be null");

        double celsius;
        switch (from.toUpperCase()) {
            case "C" -> celsius = value;
            case "F" -> celsius = (value - 32) * 5.0 / 9.0;
            case "K" -> celsius = value - 273.15;
            default -> throw new IllegalArgumentException("Invalid from scale: " + from);
        }

        return switch (to.toUpperCase()) {
            case "C" -> celsius;
            case "F" -> celsius * 9.0 / 5.0 + 32;
            case "K" -> celsius + 273.15;
            default -> throw new IllegalArgumentException("Invalid to scale: " + to);
        };
    }

    /**
     * Inner class for expression evaluation.
     */
    private static class ExpressionEvaluator {
        private String expression;
        private int pos;

        double evaluate(String expr) {
            this.expression = expr.replaceAll("\\s+", "");
            this.pos = 0;
            double result = parseExpression();
            if (pos < expression.length()) {
                throw new IllegalArgumentException("Unexpected character at position " + pos);
            }
            return result;
        }

        private double parseExpression() {
            double result = parseTerm();
            while (pos < expression.length()) {
                char op = expression.charAt(pos);
                if (op == '+' || op == '-') {
                    pos++;
                    double term = parseTerm();
                    if (op == '+') result += term;
                    else result -= term;
                } else {
                    break;
                }
            }
            return result;
        }

        private double parseTerm() {
            double result = parseFactor();
            while (pos < expression.length()) {
                char op = expression.charAt(pos);
                if (op == '*' || op == '/') {
                    pos++;
                    double factor = parseFactor();
                    if (op == '*') result *= factor;
                    else result /= factor;
                } else {
                    break;
                }
            }
            return result;
        }

        private double parseFactor() {
            if (pos >= expression.length()) {
                throw new IllegalArgumentException("Unexpected end of expression");
            }
            char c = expression.charAt(pos);
            if (c == '(') {
                pos++;
                double result = parseExpression();
                if (pos >= expression.length() || expression.charAt(pos) != ')') {
                    throw new IllegalArgumentException("Missing closing parenthesis");
                }
                pos++;
                return result;
            }
            // Parse number
            int start = pos;
            while (pos < expression.length() && (Character.isDigit(expression.charAt(pos)) || expression.charAt(pos) == '.')) {
                pos++;
            }
            if (start == pos) {
                throw new IllegalArgumentException("Expected number at position " + pos);
            }
            return Double.parseDouble(expression.substring(start, pos));
        }
    }
}