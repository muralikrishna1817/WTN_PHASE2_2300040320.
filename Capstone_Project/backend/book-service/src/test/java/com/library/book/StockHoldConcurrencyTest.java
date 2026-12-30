package com.library.book;

import com.library.book.dto.StockHoldRequest;
import com.library.book.entity.Author;
import com.library.book.entity.Book;
import com.library.book.entity.Category;
import com.library.book.exception.ApiException;
import com.library.book.repository.AuthorRepository;
import com.library.book.repository.BookRepository;
import com.library.book.repository.CategoryRepository;
import com.library.book.service.StockHoldService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class StockHoldConcurrencyTest {

    @Autowired
    private StockHoldService stockHoldService;

    @Autowired
    private BookRepository bookRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private AuthorRepository authorRepository;

    @Test
    void concurrentHoldsForSingleCopyNeverDriveAvailableCopiesNegative() throws InterruptedException {
        Category cat = categoryRepository.findAll().get(0);
        Author author = authorRepository.findAll().get(0);

        Book singleCopyBook = new Book();
        singleCopyBook.setIsbn("978-CONCURRENT-1");
        singleCopyBook.setTitle("Single Copy Concurrency Test");
        singleCopyBook.setTotalCopies(1);
        singleCopyBook.setAvailableCopies(1);
        singleCopyBook.setActive(true);
        singleCopyBook.setCategory(cat);
        singleCopyBook.setAuthors(Set.of(author));
        Long bookId = bookRepository.save(singleCopyBook).getId();

        int threads = 6;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch startGate = new CountDownLatch(1);
        CountDownLatch doneGate = new CountDownLatch(threads);
        AtomicInteger successCount = new AtomicInteger();
        AtomicInteger conflictCount = new AtomicInteger();

        for (int i = 0; i < threads; i++) {
            pool.submit(() -> {
                try {
                    startGate.await();
                    stockHoldService.holdStock(new StockHoldRequest(UUID.randomUUID().toString(), bookId));
                    successCount.incrementAndGet();
                } catch (ApiException ex) {
                    if ("OUT_OF_STOCK".equals(ex.getCode())) {
                        conflictCount.incrementAndGet();
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    doneGate.countDown();
                }
            });
        }

        startGate.countDown();
        doneGate.await(15, TimeUnit.SECONDS);
        pool.shutdown();

        Book reloaded = bookRepository.findById(bookId).orElseThrow();
        assertThat(successCount.get()).isEqualTo(1);
        assertThat(conflictCount.get()).isEqualTo(threads - 1);
        assertThat(reloaded.getAvailableCopies()).isZero();
    }
}
