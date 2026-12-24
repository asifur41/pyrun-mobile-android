def divide(a, b):
    try:
        return a / b
    except ZeroDivisionError:
        print("You cannot divide by zero.")
        return None


print(divide(10, 2))
print(divide(1, 0))

# Remove the "#" below, run again, then tap the line number in the error.
# print(int("not a number"))
