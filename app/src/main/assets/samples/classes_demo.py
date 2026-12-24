from dataclasses import dataclass


@dataclass
class Book:
    title: str
    author: str
    pages: int

    def is_long(self) -> bool:
        return self.pages > 300


shelf = [Book("Dune", "Frank Herbert", 412), Book("Emma", "Jane Austen", 280)]
for book in shelf:
    print(book, "- long" if book.is_long() else "- short")
