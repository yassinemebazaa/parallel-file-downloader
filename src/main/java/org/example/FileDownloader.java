package org.example;

import java.io.*;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.concurrent.*;

/**
 * A file downloader that supports parallel chunk downloading using HTTP Range requests.
 */
public class FileDownloader {
    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final int chunkSize;
    private final ExecutorService executor;
    
    public FileDownloader(int chunkSize, int threads) {
        this.chunkSize = chunkSize;
        this.executor = Executors.newFixedThreadPool(threads);
    }



    long getFileSize(String url) throws IOException, InterruptedException {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(url)).method("HEAD", HttpRequest.BodyPublishers.noBody()).build();
       
        HttpResponse<Void> res = httpClient.send(req, HttpResponse.BodyHandlers.discarding());

        //res.headers().map().forEach((key, values) -> System.out.println("  " + key + ": " + values));
    
        // Check Accept-Ranges
        boolean supportsRanges = res.headers().firstValue("Accept-Ranges")
                .map("bytes"::equalsIgnoreCase)
                .orElse(false);

        if (!supportsRanges) {
           throw new IOException("Server does not support ranges");
        }
        
        // Get Content-Length, filtering out 0 values (MockWebServer quirk)
        return res.headers().allValues("Content-Length")
            .stream()
            .map(Long::parseLong)
            .findFirst()
            .orElseThrow(() -> new IOException("Missing or invalid Content-Length"));
    }


    private void downloadChunk(String url, long start, long end, int idx, Path dir)
            throws IOException, InterruptedException {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("Range", "bytes=" + start + "-" + end)
                .build();

        HttpResponse<InputStream> res = httpClient.send(req, HttpResponse.BodyHandlers.ofInputStream());

        byte[] chunkData = res.body().readAllBytes();
        Files.write(dir.resolve("chunk_" + idx), chunkData);
    }


    
    public void download(String url, String outputPath) throws Exception{

        long fileSize = getFileSize(url);
        int numChunks = (int) Math.ceil((double) fileSize / chunkSize);

        // Download chunks in parallel
        Path tempDir = Files.createTempDirectory("chunks");
        List<Future<?>> futures = new ArrayList<>();
        
        for (int i = 0; i < numChunks; i++) {
            long start = (long) i * chunkSize;
            long end = Math.min(start + chunkSize - 1, fileSize - 1);
            int idx = i;

            futures.add(executor.submit(() -> {
                try {
                    downloadChunk(url, start, end, idx, tempDir);
                } catch (IOException | InterruptedException e) {
                    System.err.println("[ERROR] Failed to download chunk " + idx + ": " + e.getMessage());
                    throw new RuntimeException(e);
                }
            }));
        }
        
        // Wait for all downloads to finish before combining
        for (Future<?> f : futures) {
            f.get();
        }
        
        // Combine and Cleanup
        combineChunks(tempDir, numChunks, outputPath);
        cleanup(tempDir);
    }
    

    

    
    private void combineChunks(Path dir, int count, String output) throws IOException {
        try (FileOutputStream fos = new FileOutputStream(output)) {
            for (int i = 0; i < count; i++) {
                fos.write(Files.readAllBytes(dir.resolve("chunk_" + i)));
            }
        }
    }


    private void cleanup(Path dir) throws IOException {
        Files.walk(dir).sorted(Comparator.reverseOrder()).forEach(p -> {
            try { Files.delete(p); } catch (IOException e) { }
        });
    }

    
    public void shutdown() throws InterruptedException {
        executor.shutdown();
        executor.awaitTermination(30, TimeUnit.SECONDS);
    }

    public boolean supportsRangeRequests(String fileUrl) {
        return true;
    }
}