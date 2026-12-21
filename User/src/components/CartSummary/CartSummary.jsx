import './CartSummary.css';
import { useContext, useState } from 'react';
import { AppContext } from '../../context/AppContext.jsx';
import { createOrder, markOrderPaymentFailed } from '../../service/OrderService.js';
import {createRazorpayOrder, verifyPayment} from '../../service/PaymentService.js';
import toast from 'react-hot-toast';
import { AppConstants } from '../../util/constant.js';
import ReceiptPopup from '../ReceiptPopup/ReceiptPopup.jsx';

const CartSummary = ({customerName,setCustomerName,mobileNumber,setMobileNumber}) => {
    const {cartItems,clearCart} = useContext(AppContext);
    const [isProcessing,setIsProcessing] = useState(false);
    const [orderDetails , setOrderDetails] =useState(null);
    const [showPopup , setShowPopup] = useState(false);
    
    
    const totalAmount = cartItems.reduce((total, item) => total + (item.price * item.quantity), 0);
    const tax = (totalAmount * 0.01)// 1% tax
    const grandTotal = (totalAmount + tax);

    const clearAll = () => {
        setCustomerName("");
        setMobileNumber("");
        clearCart();
    }
    const placeOrder = () => {
        setShowPopup(true);
        clearAll();
    }
    const HandlePrintReceipt = () => {
        window.print();
    }

    const loadRazorpayScript = () => {
        return new Promise((resolve, reject) => {
            const script = document.createElement('script');
            script.src = "https://checkout.razorpay.com/v1/checkout.js";
            script.onload = () => resolve(true);
            script.onerror = () => resolve(false);
            document.body.appendChild(script);
        })
    }

    // An unpaid order is kept as a FAILED record on the server instead of being deleted.
    // If it turns out to be paid already, the server refuses (409) and nothing changes.
    const markOrderUnpaid = async(orderId) => {
        try{
            await markOrderPaymentFailed(orderId);
        } catch(error) {
            console.error(error);
        }
    }

    const completePayment = async (paymentMode) => {
        if(!customerName || !mobileNumber ) {
            toast.error("Please fill customer details");
            return;
        }
        if(cartItems.length === 0){
            toast.error("Cart is empty");
            return;
        }
        // Only WHICH items and HOW MANY are sent. The server reads the prices from the database
        // and works out subtotal, tax and total itself (the figures on screen are just a preview).
        const orderData = {
            customerName,
            phoneNumber: mobileNumber,
            cartItems: cartItems.map((item) => ({ itemId: item.itemId, quantity: item.quantity })),
            paymentMethod : paymentMode.toUpperCase()
        }
        setIsProcessing(true);
        try{
            const response = await createOrder(orderData);
            const savedData = response.data;
            if(response.status === 201 && paymentMode === "cash"){
                toast.success("Cash Received");
                setOrderDetails(savedData);
            }
            else if (response.status === 201 && paymentMode === "upi"){

                const razorpayLoaded = await loadRazorpayScript(paymentMode);
                if(!razorpayLoaded){
                    toast.error("Unable to load razorpay");
                    await markOrderUnpaid(savedData.orderId);
                    return ;
                }
                // create razorpay order: we only say WHICH order; the server uses the saved total
                let razorpayResponse;
                try {
                    razorpayResponse = await createRazorpayOrder({ orderId: savedData.orderId });
                } catch (paymentStartError) {
                    console.error(paymentStartError);
                    await markOrderUnpaid(savedData.orderId);
                    toast.error("Could not start the payment");
                    return;
                }
                const options = {
                    key: AppConstants.RAZORPAY_KEY_ID,
                    amount: razorpayResponse.data.amount,
                    currency: razorpayResponse.data.currency,
                    order_id: razorpayResponse.data.id,
                    name: "My Retail Shop",
                    description : "Order Payment",
                    handler : async function (response) {
                        // TODO : verify the payment
                        await verifyPaymentHandler(response,savedData);
                    },
                    prefill : {
                        name:customerName,
                        contact:mobileNumber
                    },
                    theme : {
                        color: "#3399cc"
                    },
                    modal : {
                        ondismiss : async () => {
                            await markOrderUnpaid(savedData.orderId);
                            toast.error("Payment cancelled");
                        }
                    },
                };
            
                const rzp = new window.Razorpay(options);
                rzp.on("payment.failed" , async (response) => {
                    await markOrderUnpaid(savedData.orderId);
                    toast.error("Payment failed");
                    console.error(response.error.description);
                });
                rzp.open();
            }
        }catch(error){
            console.error(error);
            toast.error("Payment Processing failed");
        }finally{
            setIsProcessing(false);
        }
    }

    const verifyPaymentHandler = async (response , savedOrder)  => {
        const paymentData = {
            razorpayOrderId : response.razorpay_order_id,
            razorpayPaymentId : response.razorpay_payment_id,
            razorpaySignature : response.razorpay_signature,
            orderId : savedOrder.orderId
        };
        try{
           const paymentResponse = await verifyPayment(paymentData); 
            if(paymentResponse.status === 200){
                toast.success("payment successful");
                // the server's confirmed order, including its payment details
                setOrderDetails(paymentResponse.data);
            }else{
                toast.error("payment Processing failed");
            }
        }catch(error){
            console.error(error);
            toast.error("payment failed");
        }
    };

    return (
        <div className="mt-2">
            <div className="cart-summary-details">
                <div className="d-flex justify-content-between mb-2">
                    <span className="text-light">Item: </span>
                    <span className="text-light">₹{totalAmount.toFixed(2)}</span>
                </div>
                <div className="d-flex justify-content-between mb-2">
                    <span className='text-light'>Tax (1%):</span>
                    <span className="text-light">₹{tax.toFixed(2)}</span>
                </div>
                <div className="d-flex justify-content-between mb-2">
                    <span className='text-light'>Total:</span>
                    <span className="text-light">₹{grandTotal.toFixed(2)}</span>
                </div>

                <div className="d-flex gap-3">
                    <button className="btn btn-success flex-grow-1"
                        onClick={() => completePayment("cash")}
                        disabled={isProcessing}
                    >
                        {isProcessing ? "Processing..." : "Cash"}
                    </button>
                    <button className="btn btn-primary flex-grow-1"
                        onClick={() => completePayment("upi")}
                        disabled={isProcessing}
                    >
                        {isProcessing ? "Processing..." : "UPI"}
                    </button>
                </div>
                <div className="d-flex gap-3 mt-3">
                    <button className="btn btn-warning flex-grow-1"
                        onClick={placeOrder}
                        disabled={isProcessing || !orderDetails}
                    >
                        Place Order
                    </button>
                </div>
                {
                    showPopup && (
                        <ReceiptPopup
                            orderDetails={{
                                ...orderDetails,
                                razorpayOrderId:orderDetails.paymentDetails?.razorpayOrderId,
                                razorpayPaymentId:orderDetails.paymentDetails?.razorpayPaymentId,
                            }}
                            onClose={() => setShowPopup(false)}
                            onPrint={HandlePrintReceipt}

                        />
                    )
                }
                
            </div>
        </div>
    )
}
export default CartSummary;