# Files you create are saved inside this project's folder.
with open("notes.txt", "w", encoding="utf-8") as f:
    f.write("first line\nsecond line\n")

with open("notes.txt", encoding="utf-8") as f:
    for number, line in enumerate(f, start=1):
        print(number, line.rstrip())
