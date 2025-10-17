package com.javatechie.service;


import com.javatechie.entity.Stock;
import com.javatechie.grpc.*;
import com.javatechie.repository.StockRepository;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.grpc.server.service.GrpcService;

@GrpcService // spring boot'a bu sinifin bir gRPC servisi oldugunu soyler.
public class StockTradingServiceImpl extends StockTradingServiceGrpc.StockTradingServiceImplBase {

    private final StockRepository stockRepository;

    public StockTradingServiceImpl(StockRepository stockRepository){
        this.stockRepository = stockRepository;
    }

    @Override
    public void getStockPrice(StockRequest request,
                              StreamObserver<StockResponse> responseObserver) {

        String stockSymbol = request.getStockSymbol(); // 1. istekteki sembolu al

        // 2. veritabaninda sembole karsilik gelen kaydi bul
        Stock stockEntity = stockRepository.findByStockSymbol(stockSymbol);

        // 3. db objesini (StockEntity), gRPC'nin ihtiyacı olan StockResponse formatina donustur.
        StockResponse stockResponse = StockResponse.newBuilder()
                .setStockSymbol(stockEntity.getStockSymbol())
                .setPrice(stockEntity.getPrice())
                .setTimestamp(stockEntity.getLastUpdated().toString())
                .build();

        // 4. cevabi istemciye gönder
        responseObserver.onNext(stockResponse);

        // 5. islemi bitir
        responseObserver.onCompleted();
    }

    @Override
    public void multipyNumbers(MultipyRequest request,
                               StreamObserver<MultipyResponse> responseObserver) {

        // 1. istekten sayilari aliyoruz
        double num1 = request.getNumber1();
        double num2 = request.getNumber2();

        // 2. is mantigi carpiyoruz
        double calculatedResult = num1*num2;

        // 3. yanit objesini, (multipyResponse) olustur
        MultipyResponse multipyResponse = MultipyResponse.newBuilder()
                .setResult(calculatedResult)
                .setMessage("Multiplication successful: " + num1 + " * " + num2 + " = " + calculatedResult)
                .build();

        // 4. cevabi gonder ve islemi tamamla
        responseObserver.onNext(multipyResponse);
        responseObserver.onCompleted();
    }

    // yazma metodu: veri tabanında yeni kayit olusturacagiz
    @Override
    public void createNewStock(CreateStockRequest request,
                               StreamObserver<CreateStockResponse> responseObserver) {

        CreateStockResponse response;
        try{
            // 1. gelen grpc isteginden veriyi alip entity objesine donusturelim
            Stock newStock = new Stock();
            newStock.setStockSymbol(request.getStockSymbol());
            newStock.setPrice(request.getInitialPrice());

            // currency alani bos gelirse default olarak USD kullanalim
            String currency = request.getCurrency();
            newStock.setCurrency(currency.isEmpty() ? "USD" : currency);

            // 2. entity'i db'ye kayit edelim
            Stock savedStock = stockRepository.save(newStock);

            // 3. basarili yaniti olustur
            response = CreateStockResponse.newBuilder()
                    .setSuccess(true)
                    .setStockId(savedStock.getId()) // Oluşturulan ID'yi geri döndür.
                    .setMessage("Stock created succesfully: " + savedStock.getStockSymbol())
                    .build();

            responseObserver.onNext(response);

        } catch (DataIntegrityViolationException e){
            // hata kontrolu: ayni sembol daha once eklenmisse
            responseObserver.onError(
                    Status.ALREADY_EXISTS.withDescription("Stock symbol '" + request.getStockSymbol() + "' already exists.")
                            .asException()
            );
            return;
        } catch (Exception e){
            // genel hata yakalama
            responseObserver.onError(
                    io.grpc.Status.INTERNAL.withDescription("An internal error occurred: " + e.getMessage())
                            .asRuntimeException()
            );
            return;
        }

        responseObserver.onCompleted();

    }
}
