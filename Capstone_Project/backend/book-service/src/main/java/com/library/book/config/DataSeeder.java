package com.library.book.config;

import com.library.book.entity.Author;
import com.library.book.entity.Book;
import com.library.book.entity.Category;
import com.library.book.repository.AuthorRepository;
import com.library.book.repository.BookRepository;
import com.library.book.repository.CategoryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;

@Component
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final CategoryRepository categoryRepository;
    private final AuthorRepository authorRepository;
    private final BookRepository bookRepository;

    public DataSeeder(
            CategoryRepository categoryRepository,
            AuthorRepository authorRepository,
            BookRepository bookRepository) {
        this.categoryRepository = categoryRepository;
        this.authorRepository = authorRepository;
        this.bookRepository = bookRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (bookRepository.count() > 0) {
            return;
        }

        Category cs = getOrCreateCategory("Computer Science");
        Category se = getOrCreateCategory("Software Engineering");
        Category fiction = getOrCreateCategory("Fiction");
        Category science = getOrCreateCategory("Science");
        Category history = getOrCreateCategory("History");
        Category math = getOrCreateCategory("Mathematics");

        Author martin = getOrCreateAuthor("Robert C. Martin");
        Author fowler = getOrCreateAuthor("Martin Fowler");
        Author bloch = getOrCreateAuthor("Joshua Bloch");
        Author kleppmann = getOrCreateAuthor("Martin Kleppmann");
        Author walls = getOrCreateAuthor("Craig Walls");
        Author cormen = getOrCreateAuthor("Thomas H. Cormen");
        Author gamma = getOrCreateAuthor("Erich Gamma");
        Author knuth = getOrCreateAuthor("Donald E. Knuth");
        Author orwell = getOrCreateAuthor("George Orwell");
        Author tolkien = getOrCreateAuthor("J.R.R. Tolkien");
        Author herbert = getOrCreateAuthor("Frank Herbert");
        Author hawking = getOrCreateAuthor("Stephen Hawking");
        Author sagan = getOrCreateAuthor("Carl Sagan");
        Author harari = getOrCreateAuthor("Yuval Noah Harari");
        Author strang = getOrCreateAuthor("Gilbert Strang");
        Author hunt = getOrCreateAuthor("Andrew Hunt");
        Author thomas = getOrCreateAuthor("David Thomas");

        List<Book> books = List.of(
                createBook("978-0132350884", "Clean Code", "A handbook of agile software craftsmanship.", 2008, 4, se, List.of(martin)),
                createBook("978-0134757599", "Refactoring", "Improving the design of existing code.", 2018, 3, se, List.of(fowler)),
                createBook("978-0134685991", "Effective Java", "Best practices for the Java platform.", 2018, 5, cs, List.of(bloch)),
                createBook("978-1449373320", "Designing Data-Intensive Applications", "Reliable, scalable, and maintainable systems.", 2017, 3, cs, List.of(kleppmann)),
                createBook("978-1617297571", "Spring in Action", "Comprehensive guide to Spring Boot and Spring Cloud.", 2022, 4, cs, List.of(walls)),
                createBook("978-0262046305", "Introduction to Algorithms", "Standard reference on algorithms and data structures.", 2022, 3, cs, List.of(cormen)),
                createBook("978-0201633610", "Design Patterns", "Elements of reusable object-oriented software.", 1994, 2, se, List.of(gamma)),
                createBook("978-0201896831", "The Art of Computer Programming Vol. 1", "Fundamental algorithms by Donald Knuth.", 1997, 2, cs, List.of(knuth)),
                createBook("978-0135957059", "The Pragmatic Programmer", "Your journey to mastery.", 2019, 4, se, List.of(hunt, thomas)),
                createBook("978-0134494166", "Clean Architecture", "A craftsman's guide to software structure.", 2017, 3, se, List.of(martin)),
                createBook("978-0321125217", "Domain-Driven Design", "Tackling complexity in the heart of software.", 2003, 2, se, List.of(fowler)),
                createBook("978-0451524935", "1984", "Classic dystopian political fiction.", 1949, 5, fiction, List.of(orwell)),
                createBook("978-0547928227", "The Hobbit", "Fantasy novel following Bilbo Baggins.", 1937, 4, fiction, List.of(tolkien)),
                createBook("978-0441172719", "Dune", "Epic science fiction set on Arrakis.", 1965, 1, fiction, List.of(herbert)),
                createBook("978-0553380163", "A Brief History of Time", "From the Big Bang to black holes.", 1998, 3, science, List.of(hawking)),
                createBook("978-0345539434", "Cosmos", "A personal voyage through space and science.", 1980, 3, science, List.of(sagan)),
                createBook("978-0062316097", "Sapiens", "A brief history of humankind.", 2015, 4, history, List.of(harari)),
                createBook("978-0062464316", "Homo Deus", "A brief history of tomorrow.", 2017, 2, history, List.of(harari)),
                createBook("978-0980232776", "Introduction to Linear Algebra", "Foundational linear algebra textbook.", 2016, 4, math, List.of(strang)),
                createBook("978-0544003415", "The Lord of the Rings", "High-fantasy trilogy volume.", 1954, 2, fiction, List.of(tolkien))
        );

        bookRepository.saveAll(books);
        log.info("Seeded {} books into book_db", books.size());
    }

    private Category getOrCreateCategory(String name) {
        return categoryRepository.findByNameIgnoreCase(name)
                .orElseGet(() -> categoryRepository.save(new Category(name)));
    }

    private Author getOrCreateAuthor(String name) {
        return authorRepository.findByNameIgnoreCase(name)
                .orElseGet(() -> authorRepository.save(new Author(name)));
    }

    private Book createBook(
            String isbn,
            String title,
            String description,
            int year,
            int copies,
            Category category,
            List<Author> authors) {
        Book book = new Book();
        book.setIsbn(isbn);
        book.setTitle(title);
        book.setDescription(description);
        book.setPublishedYear(year);
        book.setTotalCopies(copies);
        book.setAvailableCopies(copies);
        book.setActive(true);
        book.setCategory(category);
        book.setAuthors(new LinkedHashSet<>(authors));
        return book;
    }
}
