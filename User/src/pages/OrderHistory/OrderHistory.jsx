// import { useEffect, useState } from "react";
// import "./OrderHistory.css";
// import { latestOrders, deleteOrder } from "../../service/OrderService"; // 👈 add delete API here

// const OrderHistory = () => {
//   const [orders, setOrders] = useState([]);
//   const [loading, setLoading] = useState(true);
//   const [search, setSearch] = useState("");

//   useEffect(() => {
//     const fetchOrders = async () => {
//       try {
//         const response = await latestOrders();
//         setOrders(response.data);
//       } catch (error) {
//         console.log(error);
//       } finally {
//         setLoading(false);
//       }
//     };
//     fetchOrders();
//   }, []);

//   const formatItems = (items) => {
//     return items.map((item) => `${item.name} x ${item.quantity}`).join(", ");
//   };

//   const formatDate = (dateString) => {
//     const options = {
//       year: "numeric",
//       month: "short",
//       day: "numeric",
//       hour: "2-digit",
//       minute: "2-digit",
//     };
//     return new Date(dateString).toLocaleDateString("en-US", options);
//   };

//   const handleDelete = async (orderId) => {
//     if (!window.confirm("Are you sure you want to delete this order?")) return;
//     try {
//       await deleteOrder(orderId); // 👈 backend delete API
//       setOrders(orders.filter((o) => o.orderId !== orderId));
//     } catch (err) {
//       console.error(err);
//       alert("Failed to delete order!");
//     }
//   };

//   // Filter orders by search query
//   const filteredOrders = orders.filter((order) =>
//   order.customerName.toLowerCase().includes(search.toLowerCase()) ||
//   order.phoneNumber.toLowerCase().includes(search.toLowerCase()) ||
//   order.orderId.toLowerCase().includes(search.toLowerCase()) ||
//   order.items.some(item => item.name.toLowerCase().includes(search.toLowerCase()))
// );

//   if (loading) {
//     return <div className="text-center py-4">Loading orders...</div>;
//   }

//   if (orders.length === 0) {
//     return <div className="text-center py-4">No Past Orders</div>;
//   }

//   return (
//     <div className="order-history-container">
//       <h2 className="mb-2">All Orders</h2>

//       {/* 🔍 Search Bar */}
//       <input
//         type="text"
//         placeholder="Search by customer name or phone or id ..."
//         className="form-control mb-3"
//         value={search}
//         onChange={(e) => setSearch(e.target.value)}
//       />

//       <div className="table-wrapper">
//         <table className="table table-striped table-hover">
//           <thead className="table-dark sticky-header">
//             <tr>
//               <th>Order Id</th>
//               <th>Customer</th>
//               <th>Items</th>
//               <th>Total</th>
//               <th>Payment</th>
//               <th>Status</th>
//               <th>Date</th>
//               <th>Action</th> {/* 👈 New column */}
//             </tr>
//           </thead>
//           <tbody>
//             {filteredOrders.map((order) => (
//               <tr key={order.orderId}>
//                 <td>{order.orderId}</td>
//                 <td>
//                   {order.customerName} <br />
//                   <small className="text-muted">{order.phoneNumber}</small>
//                 </td>
//                 <td>{formatItems(order.items)}</td>
//                 <td>₹{order.grandTotal}</td>
//                 <td>{order.paymentMethod}</td>
//                 <td>
//                   <span
//                     className={`badge ${
//                       order.paymentDetails?.status === "COMPLETED"
//                         ? "bg-success"
//                         : "bg-warning text-dark"
//                     }`}
//                   >
//                     {order.paymentDetails?.status || "PENDING"}
//                   </span>
//                 </td>
//                 <td>{formatDate(order.createdAt)}</td>
//                 <td>
//                   <button
//                     className="btn btn-sm btn-danger"
//                     onClick={() => handleDelete(order.orderId)}
//                   >
//                     Delete
//                   </button>
//                 </td>
//               </tr>
//             ))}

//             {filteredOrders.length === 0 && (
//               <tr>
//                 <td colSpan="8" className="text-center text-muted">
//                   No orders found
//                 </td>
//               </tr>
//             )}
//           </tbody>
//         </table>
//       </div>
//     </div>
//   );
// };

// export default OrderHistory;
import { useEffect, useState } from "react";
import "./OrderHistory.css";
import { fetchOrders, deleteOrder } from "../../service/OrderService";

const PAGE_SIZE = 20;

const OrderHistory = () => {
  const [orders, setOrders] = useState([]);
  const [loading, setLoading] = useState(true); // true only until the first response
  const [fetching, setFetching] = useState(false); // true while any page is loading
  const [error, setError] = useState("");
  const [searchInput, setSearchInput] = useState("");
  const [query, setQuery] = useState({ search: "", page: 0 });
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [reloadKey, setReloadKey] = useState(0);

  // Wait until the user stops typing (400 ms) before asking the server; go back to page 1 on a new search
  useEffect(() => {
    const timer = setTimeout(() => {
      const next = searchInput.trim();
      setQuery((q) => (q.search === next ? q : { search: next, page: 0 }));
    }, 400);
    return () => clearTimeout(timer);
  }, [searchInput]);

  // Load one page whenever the page / search changes (or after a delete)
  useEffect(() => {
    let ignore = false; // drops answers that arrive after a newer request was made
    const load = async () => {
      setFetching(true);
      setError("");
      try {
        const response = await fetchOrders(query.page, PAGE_SIZE, query.search);
        if (ignore) return;
        setOrders(response.data.content);
        setTotalPages(response.data.totalPages);
        setTotalElements(response.data.totalElements);
      } catch (err) {
        console.error(err);
        if (!ignore) setError("Could not load orders. Please try again.");
      } finally {
        if (!ignore) {
          setFetching(false);
          setLoading(false);
        }
      }
    };
    load();
    return () => {
      ignore = true;
    };
  }, [query, reloadKey]);

  const formatItems = (items) => {
    return (items || []).map((item) => `${item.name} x ${item.quantity}`).join(", ");
  };

  const formatDate = (dateString) => {
    const options = {
      year: "numeric",
      month: "short",
      day: "numeric",
      hour: "2-digit",
      minute: "2-digit",
    };
    return new Date(dateString).toLocaleDateString("en-US", options);
  };

  const handleDelete = async (orderId) => {
    if (!window.confirm("Are you sure you want to delete this order?")) return;
    try {
      await deleteOrder(orderId);
      if (orders.length === 1 && query.page > 0) {
        // that was the last row on this page: step back one page
        setQuery((q) => ({ ...q, page: q.page - 1 }));
      } else {
        setReloadKey((k) => k + 1);
      }
    } catch (err) {
      console.error(err);
      alert("Failed to delete order!");
    }
  };

  if (loading) {
    return <div className="text-center py-4">Loading orders...</div>;
  }

  if (error && orders.length === 0) {
    return (
      <div className="text-center py-4">
        <p className="text-danger">{error}</p>
        <button className="btn btn-outline-dark btn-sm" onClick={() => setReloadKey((k) => k + 1)}>
          Retry
        </button>
      </div>
    );
  }

  if (orders.length === 0 && !query.search && !searchInput.trim()) {
    return <div className="text-center py-4">No Past Orders</div>;
  }

  return (
    <div className="order-history-container">
      <h2 className="mb-2">All Orders</h2>

      {/* Search Bar (searches all orders on the server) */}
      <input
        type="text"
        placeholder="Search by customer name or phone or id or item ..."
        className="form-control mb-3"
        value={searchInput}
        onChange={(e) => setSearchInput(e.target.value)}
      />

      {error && <div className="alert alert-danger py-2">{error}</div>}

      <div className="table-wrapper" style={{ opacity: fetching ? 0.6 : 1 }}>
        <table className="table table-striped table-hover">
          <thead className="table-dark sticky-header">
            <tr>
              <th>Order Id</th>
              <th>Customer</th>
              <th>Items</th>
              <th>Total</th>
              <th>Payment</th>
              <th>Status</th>
              <th>Date</th>
              <th>Action</th>
            </tr>
          </thead>
          <tbody>
            {orders.map((order) => (
              <tr key={order.orderId}>
                <td>{order.orderId}</td>
                <td>
                  {order.customerName} <br />
                  <small className="text-muted">{order.phoneNumber}</small>
                </td>
                <td>{formatItems(order.items)}</td>
                <td>₹{order.grandTotal}</td>
                <td>{order.paymentMethod}</td>
                <td>
                  <span
                    className={`badge ${
                      order.paymentDetails?.status === "COMPLETED"
                        ? "bg-success"
                        : "bg-warning text-dark"
                    }`}
                  >
                    {order.paymentDetails?.status || "PENDING"}
                  </span>
                </td>
                <td>{formatDate(order.createdAt)}</td>
                <td>
                  <button
                    className="btn btn-sm btn-danger"
                    onClick={() => handleDelete(order.orderId)}
                  >
                    Delete
                  </button>
                </td>
              </tr>
            ))}

            {orders.length === 0 && (
              <tr>
                <td colSpan="8" className="text-center text-muted">
                  No orders found
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </div>

      {/* Pagination */}
      <div className="d-flex justify-content-between align-items-center mt-3">
        <small className="text-muted">
          {totalElements} {totalElements === 1 ? "order" : "orders"} · Page {query.page + 1} of{" "}
          {Math.max(totalPages, 1)}
        </small>
        <div className="btn-group">
          <button
            className="btn btn-outline-secondary btn-sm"
            disabled={query.page === 0 || fetching}
            onClick={() => setQuery((q) => ({ ...q, page: q.page - 1 }))}
          >
            Previous
          </button>
          <button
            className="btn btn-outline-secondary btn-sm"
            disabled={query.page + 1 >= totalPages || fetching}
            onClick={() => setQuery((q) => ({ ...q, page: q.page + 1 }))}
          >
            Next
          </button>
        </div>
      </div>
    </div>
  );
};

export default OrderHistory;
