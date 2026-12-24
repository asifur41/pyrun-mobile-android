import random

secret = random.randint(1, 100)
tries = 0

print("I picked a number from 1 to 100.")
while True:
    text = input("Your guess: ")
    if not text.isdigit():
        print("Please type a whole number.")
        continue
    tries += 1
    guess = int(text)
    if guess < secret:
        print("Too low.")
    elif guess > secret:
        print("Too high.")
    else:
        print(f"Correct! You needed {tries} tries.")
        break
