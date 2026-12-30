package com.library.book.repository;

import com.library.book.entity.Book;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface BookRepository extends JpaRepository<Book, Long> {

    boolean existsByIsbnIgnoreCase(String isbn);

    Optional<Book> findByIsbnIgnoreCase(String isbn);

    @EntityGraph(attributePaths = {"category", "authors"})
    Optional<Book> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"category", "authors"})
    @Query(
            value = """
                    SELECT DISTINCT b FROM Book b
                    LEFT JOIN b.authors a
                    WHERE (:includeInactive = true OR b.active = true)
                      AND (:categoryId IS NULL OR b.category.id = :categoryId)
                      AND (:authorId IS NULL OR a.id = :authorId)
                      AND (:availableOnly = false OR b.availableCopies > 0)
                      AND (:query IS NULL OR :query = '' OR
                           LOWER(b.title) LIKE LOWER(CONCAT('%', :query, '%')) OR
                           LOWER(b.isbn) LIKE LOWER(CONCAT('%', :query, '%')) OR
                           LOWER(a.name) LIKE LOWER(CONCAT('%', :query, '%')))
                    """,
            countQuery = """
                    SELECT COUNT(DISTINCT b) FROM Book b
                    LEFT JOIN b.authors a
                    WHERE (:includeInactive = true OR b.active = true)
                      AND (:categoryId IS NULL OR b.category.id = :categoryId)
                      AND (:authorId IS NULL OR a.id = :authorId)
                      AND (:availableOnly = false OR b.availableCopies > 0)
                      AND (:query IS NULL OR :query = '' OR
                           LOWER(b.title) LIKE LOWER(CONCAT('%', :query, '%')) OR
                           LOWER(b.isbn) LIKE LOWER(CONCAT('%', :query, '%')) OR
                           LOWER(a.name) LIKE LOWER(CONCAT('%', :query, '%')))
                    """
    )
    Page<Book> searchBooks(
            @Param("query") String query,
            @Param("categoryId") Long categoryId,
            @Param("authorId") Long authorId,
            @Param("availableOnly") boolean availableOnly,
            @Param("includeInactive") boolean includeInactive,
            Pageable pageable);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE Book b SET b.availableCopies = b.availableCopies - 1 " +
            "WHERE b.id = :bookId AND b.availableCopies > 0 AND b.active = true")
    int decrementAvailableCopies(@Param("bookId") Long bookId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE Book b SET b.availableCopies = b.availableCopies + 1 " +
            "WHERE b.id = :bookId AND b.availableCopies < b.totalCopies")
    int incrementAvailableCopies(@Param("bookId") Long bookId);
}
