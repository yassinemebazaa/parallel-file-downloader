package org.example;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.ExecutionException;

/**
 * Main class demonstrating how to use the FileDownloader.
 */

public class Main {
    
    public static void main(String[] args) throws InterruptedException {
        // Example usage:
        // Start running HTTP server first:
        //   docker run --rm -p 8080:80 -v /path/to/your/local/directory:/usr/local/apache2/htdocs/ httpd:latest
        
        FileDownloader downloader = new FileDownloader(
                1024 * 1024,  // 1MB chunks
                4              // 4 parallel threads
        );
        
        try {
            // Example : Download a file with parallel chunks
            String fileUrl = "http://localhost:8080/test-file.txt";
            String outputPath = "downloaded_file.txt";
            
            System.out.println("Starting file download from");
            System.out.println("URL: " + fileUrl);
            System.out.println("Output: " + outputPath);
            

            long fileSize = downloader.getFileSize(fileUrl);
            System.out.println("File size: " + formatBytes(fileSize));

            
            // Download the file 
            long startTime = System.currentTimeMillis();
            downloader.download(fileUrl, outputPath);
            long endTime = System.currentTimeMillis();
            
            // Verify download
            if (Files.exists(Paths.get(outputPath))) {
                long downloadedSize = Files.size(Paths.get(outputPath));
                System.out.println("Download completed successfully");
                System.out.println("Downloaded size: " + formatBytes(downloadedSize));
                System.out.println("Time taken: " + (endTime - startTime) + " ms");
            } else {
                System.out.println("Download failed, output file not found");
            }
            
        } catch (IOException e) {
            System.err.println("I/O Error: " + e.getMessage());
            e.printStackTrace();
        } catch (InterruptedException e) {
            System.err.println("Download interrupted: " + e.getMessage());
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            throw new RuntimeException(e);
        } finally {
            downloader.shutdown();
        }
    }
    
    /**
     * Formats bytes into a human-readable string.
     *
     * @param bytes the number of bytes
     * @return formatted string (e.g., "1.5 MB")
     */
    private static String formatBytes(long bytes) {
        if (bytes <= 0) return "0 B";
        final String[] units = new String[]{"B", "KB", "MB", "GB", "TB"};
        int digitGroups = (int) (Math.log10(bytes) / Math.log10(1024));
        return String.format("%.1f %s", bytes / Math.pow(1024, digitGroups), units[digitGroups]);
    }
}