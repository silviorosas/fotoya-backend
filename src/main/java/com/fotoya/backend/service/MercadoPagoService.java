package com.fotoya.backend.service;

import com.fotoya.backend.model.Order;
import com.fotoya.backend.model.OrderItem;
import com.mercadopago.resources.payment.Payment;
import com.mercadopago.resources.preference.Preference;

import java.util.List;

public interface MercadoPagoService {

    /**
     * Crea una preferencia de pago en Mercado Pago (Checkout Pro) para una orden dada.
     *
     * @param order Orden generada.
     * @param items Lista de fotografías adquiridas.
     * @return Objeto Preference de Mercado Pago con el init_point para pagar.
     */
    Preference createPaymentPreference(Order order, List<OrderItem> items);

    /**
     * Consulta el estado en tiempo real de un pago en Mercado Pago por su ID.
     *
     * @param paymentId Identificador numérico del pago en Mercado Pago.
     * @return Objeto Payment con los datos del pago y su estado (approved, rejected, etc.).
     */
    Payment getPaymentById(Long paymentId);
}
