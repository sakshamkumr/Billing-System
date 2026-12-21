import axios from "axios"

export const latestOrders = async () => {
    return await axios.get("http://localhost:8080/api/v1.0/orders/latest",{headers:{'Authorization':`Bearer ${localStorage.getItem("token")}`}})
}

export const fetchOrders = async (page = 0, size = 20, search = "", status = "") => {
    return await axios.get("http://localhost:8080/api/v1.0/orders", {
        params: { page, size, search, status },
        headers: {'Authorization':`Bearer ${localStorage.getItem("token")}`}
    })
}

export const createOrder = async (order) => {
    return await axios.post("http://localhost:8080/api/v1.0/orders",order,{headers:{'Authorization':`Bearer ${localStorage.getItem("token")}`}})
}

export const deleteOrder = async (id) => {
    return await axios.delete(`http://localhost:8080/api/v1.0/orders/${id}`,{headers:{'Authorization':`Bearer ${localStorage.getItem("token")}`}})
}

// The payment was cancelled or failed: the server keeps the order as FAILED (it is not deleted)
export const markOrderPaymentFailed = async (id) => {
    return await axios.post(`http://localhost:8080/api/v1.0/orders/${id}/payment-failed`,{},{headers:{'Authorization':`Bearer ${localStorage.getItem("token")}`}})
}
