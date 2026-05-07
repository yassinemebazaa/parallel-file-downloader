# Parallel File Downloader

A Java-based file downloader that downloads files in parallel chunks using HTTP Range requests.

## Features

-  **Parallel Downloads**: Downloads multiple file chunks concurrently using `ExecutorService`
-  **HTTP Range Requests**: Uses HTTP 206 Partial Content responses for efficient chunk downloading
-  **Configurable**: Adjustable chunk size and thread count
-  **Robust Error Handling**: Validates server capabilities, file sizes, and chunk integrity



## How It Works

1. **HEAD Request**: Get file size and verify server supports range requests
2. **Chunk Calculation**: Split file into chunks (default 256KB each)
3. **Parallel Download**: Download chunks concurrently using thread pool
4. **Combine**: Merge chunks back into complete file
5. **Cleanup**: Remove temporary chunk files


## Usage

### Basic Example

```java
FileDownloader downloader = new FileDownloader(
    256 * 1024,  // 256KB chunks
    4            // 4 parallel threads
);

try {
    downloader.download(
        "http://example.com/largefile.zip",
        "./downloads/largefile.zip"
    );
} finally {
    downloader.shutdown();
}
```

### With Docker Test Server

```bash
# Start HTTP server serving files from current directory 
docker run --rm -p 8080:80 -v $(pwd)/files:/usr/local/apache2/htdocs/ httpd:latest

# Download file
java -cp build/classes/java/main org.example.Main \
    http://localhost:8080/test-file.bin \
    ./downloaded-file.bin
```

## Building

```bash
./gradlew build
```

## Running Tests

```bash
./gradlew test
```



## Performance

Download times depend on:
- File size
- Network bandwidth
- Chunk size (too small = overhead, too large = less parallelization)
- Number of threads (more threads = better, up to a point)


## Technical Details

- **Language**: Java 17+
- **Build System**: Gradle
- **HTTP Client**: `java.net.http.HttpClient` (standard library)
- **Testing**: JUnit 5, MockWebServer
- **Concurrency**: `ExecutorService` with fixed thread pool

## Dependencies

- **mockwebserver** (4.11.0) - For testing only
- **junit-jupiter** (5.9.2) - For testing only


## Author

Yassine Mebazaa
