package com.dostoevsky.library.dto;

/**
 * Тело запроса POST /api/readers.
 */
public class CreateReaderRequest {

    public String fullName;
    public String readerType;
    public String phone;
    public String email;
}
