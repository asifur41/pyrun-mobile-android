numbers = [5, 2, 9, 1, 7]

print("Sorted:", sorted(numbers))
print("Squares:", [n * n for n in numbers])
print("Even numbers:", [n for n in numbers if n % 2 == 0])
print("Total:", sum(numbers), "Largest:", max(numbers))
