package com.mateusz.stockassistant.stockmodule.service.stock;

import com.mateusz.stockassistant.stockmodule.controller.stock.dto.NewStockDto;
import com.mateusz.stockassistant.stockmodule.entity.OwnedStockEntity;
import com.mateusz.stockassistant.stockmodule.repository.OwnedStockRepository;
import jakarta.transaction.Transactional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;

@Service
@Slf4j
public class StockService {

    private final OwnedStockRepository ownedStockRepository;

    @Autowired
    public StockService(OwnedStockRepository ownedStockRepository) {
        this.ownedStockRepository = ownedStockRepository;
    }

    public OwnedStockEntity addStock(NewStockDto newStockDto) {
        if (ownedStockRepository.existsByTicker(newStockDto.getTicker())) {
            throw new DataIntegrityViolationException("Stock with ticker '" + newStockDto.getTicker() + "' already exists.");
        }

        OwnedStockEntity newStock = OwnedStockEntity.builder()
                .createdDate(LocalDateTime.now())
                .modifiedDate(LocalDateTime.now())
                .boughtDate(newStockDto.getBoughtDate())
                .ticker(newStockDto.getTicker())
                .name(newStockDto.getName())
                .position(newStockDto.getPosition())
                .purchasePrice(newStockDto.getPurchasePrice())
                .currency(newStockDto.getCurrency())
                .paysDividend(newStockDto.isPaysDividend())
                .note(newStockDto.getNote())
                .build();

        return ownedStockRepository.save(newStock);
    }

    public OwnedStockEntity getStock(String ticker) {
        return ownedStockRepository.findByTicker(ticker)
                .orElseThrow(() -> new NoSuchElementException("Stock with ticker '" + ticker + "' not found"));
    }

    public List<OwnedStockEntity> getAllStocks() {
        return ownedStockRepository.findAll();
    }

    @Transactional
    public String deleteStock(String ticker) {
        int numberOfStockDeleted = ownedStockRepository.deleteByTicker(ticker);
        if (numberOfStockDeleted > 0) {
            return ticker.concat(" stock has been deleted");
        } else  {
            return ticker.concat(" ticker not found, no stock has been deleted");
        }
    }
}