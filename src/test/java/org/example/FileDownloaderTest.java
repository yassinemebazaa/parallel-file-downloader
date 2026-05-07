package org.example;

import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterEach;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Comparator;

import static org.junit.jupiter.api.Assertions.*;


public class FileDownloaderTest {
    
    private FileDownloader downloader;
    private Path testDir;
    private MockWebServer mockWebServer;
    
    @BeforeEach
    void setUp() throws IOException {
        downloader = new FileDownloader(256, 1);  // Changed from 2 to 1 thread for testing
        testDir = Files.createTempDirectory("file_downloader_test_");
        mockWebServer = new MockWebServer();
        mockWebServer.start();
    }
    
    @AfterEach
    void tearDown() throws IOException, InterruptedException {
        if (downloader != null) {
            downloader.shutdown();
        }
        if (mockWebServer != null) {
            mockWebServer.shutdown();
        }
        if (testDir != null && Files.exists(testDir)) {
            Files.walk(testDir)
                    .sorted(Comparator.reverseOrder())
                    .forEach(path -> {
                        try {
                            Files.delete(path);
                        } catch (IOException ignored) {
                        }
                    });
        }
    }


    /**
     * Test 1: Verify HEAD request gets file size
     */
    @Test
    void testGetFileSizeViaHeadRequest() throws Exception {
        long expectedSize = 1048576;

        mockWebServer.enqueue(new MockResponse()
                .setHeader("Content-Length", String.valueOf(expectedSize))
                .setHeader("Accept-Ranges", "bytes")
        );

        String url = mockWebServer.url("/bigfile.bin").toString();
        long actualSize = downloader.getFileSize(url);

        assertEquals(expectedSize, actualSize, "File size should match Content-Length header");

        // Verify HEAD request was sent
        RecordedRequest request = mockWebServer.takeRequest();
        assertEquals("HEAD", request.getMethod(), "Should send HEAD request");
    }
    
    /**
     * Test 2: Basic download with HEAD + GET requests, small file
     */
    @Test
    void testBasicDownload() throws Exception {
        byte[] testData = "Hello, World!".getBytes();

        mockWebServer.enqueue(new MockResponse()
    .setResponseCode(200)
    .setHeader("Content-Length", String.valueOf(testData.length))
    .setHeader("Accept-Ranges", "bytes")
);

        // Mock GET response with Range request (206 Partial Content)
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(206)
                .setHeader("Content-Range", "bytes 0-12/13")
                .setBody(new String(testData))
        );

        // Download file
        String url = mockWebServer.url("/test.txt").toString();
        String outputPath = testDir.resolve("downloaded.txt").toString();



        downloader.download(url, outputPath);


        // Verify file
        assertTrue(Files.exists(Paths.get(outputPath)), "Downloaded file should exist");

        long fileSize = Files.size(Paths.get(outputPath));
        System.out.println("Downloaded file size: " + fileSize + " bytes");

        byte[] downloaded = Files.readAllBytes(Paths.get(outputPath));
        System.out.println("Downloaded content: '" + new String(downloaded) + "'");
        System.out.println("Downloaded content size: " + downloaded.length);

        assertArrayEquals(testData, downloaded, "Downloaded content should match original");
    }




    /**
     * Test 3: Empty file handling
     */
    @Test
    void testEmptyFileDownload() throws Exception {
        mockWebServer.enqueue(new MockResponse()
                .setHeader("Content-Length", "0")
                .setHeader("Accept-Ranges", "bytes")
        );

        String url = mockWebServer.url("/empty.txt").toString();
        String outputPath = testDir.resolve("empty.txt").toString();

        downloader.download(url, outputPath);

        assertTrue(Files.exists(Paths.get(outputPath)), "Empty file should be created");
        assertEquals(0, Files.size(Paths.get(outputPath)), "Empty file should have 0 bytes");
    }



    /**
     * Test 4: Larger file, equal size chunks
     */
    @Test
    void testLargeEqual() throws Exception {
        String testContent = "A".repeat(256) + "B".repeat(256) + "C".repeat(256) + "D".repeat(256);  // 1KB of 'ABCD' characters
        byte[] testData = testContent.getBytes(StandardCharsets.UTF_8);


        // Mock HEAD response
        mockWebServer.enqueue(new MockResponse()
            .setHeader("Content-Length", String.valueOf(testData.length))
            .setHeader("Accept-Ranges", "bytes")
        );
        
        // Mock chunk responses (256 bytes each)
        for (int i = 0; i < 4; i++) {
            int start = i * 256;
            int end = Math.min(start + 256, testData.length);
            mockWebServer.enqueue(new MockResponse()
                    .setResponseCode(206)
                    .setBody(new String(testData, start, end - start))
            );
        }
        
        // Download
        String url = mockWebServer.url("/largefile.bin").toString();
        String outputPath = testDir.resolve("largefile.bin").toString();
        downloader.download(url, outputPath);
        
        // Verify file
        byte[] downloaded = Files.readAllBytes(Paths.get(outputPath));

        assertArrayEquals(testData, downloaded, "Arrays should be equal");

    }

    /**
     * Test 5: Larger file, equal size chunks
     */
    @Test
    void testLargeUnequal() throws Exception {
        String testContent = "A".repeat(256) + "B".repeat(256) + "C".repeat(256) + "D".repeat(156);  // 1KB of 'ABCD' characters
        byte[] testData = testContent.getBytes(StandardCharsets.UTF_8);


        // Mock HEAD response
        mockWebServer.enqueue(new MockResponse()
                .setHeader("Content-Length", String.valueOf(testData.length))
                .setHeader("Accept-Ranges", "bytes")
        );

        // Mock chunk responses (256 bytes each)
        for (int i = 0; i < 4; i++) {
            int start = i * 256;
            int end = Math.min(start + 256, testData.length);
            mockWebServer.enqueue(new MockResponse()
                    .setResponseCode(206)
                    .setBody(new String(testData, start, end - start))
            );
        }

        // Download
        String url = mockWebServer.url("/largefile.bin").toString();
        String outputPath = testDir.resolve("largefile.bin").toString();
        downloader.download(url, outputPath);

        // Verify file
        byte[] downloaded = Files.readAllBytes(Paths.get(outputPath));

        assertArrayEquals(testData, downloaded, "Arrays should be equal");

    }



    

    /**
     * Test 6: Correct chunk ordering
     */
    @Test
    void testChunkOrdering() throws Exception {
        // Create test data with pattern to verify ordering
        StringBuilder testData = new StringBuilder();
        for (int i = 0; i < 10; i++) {
            testData.append(String.format("Chunk_%d|", i));
        }
        byte[] data = testData.toString().getBytes();
        
        mockWebServer.enqueue(new MockResponse()
            .setHeader("Content-Length", String.valueOf(data.length))
            .setHeader("Accept-Ranges", "bytes")
        );
        
        // Queue chunks in order (could also test out-of-order delivery)
        for (int i = 0; i < data.length; i += 256) {
            int end = Math.min(i + 256, data.length);
            mockWebServer.enqueue(new MockResponse()
                .setResponseCode(206)
                .setBody(new String(data, i, end - i))
            );
        }
        
        String url = mockWebServer.url("/ordered.txt").toString();
        String outputPath = testDir.resolve("ordered.txt").toString();
        
        downloader.download(url, outputPath);
        
        String downloaded = new String(Files.readAllBytes(Paths.get(outputPath)));
        assertEquals(testData.toString(), downloaded, "Chunks should be in correct order");
    }





}